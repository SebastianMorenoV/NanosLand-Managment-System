package com.example.negocio.estadoCuenta.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.CobranzaEventoDTO;
import com.mycompany.common.dtos.CobranzaEventoDTO.EstadoCobro;
import com.mycompany.persistencia.dominio.Cliente;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.enums.EstadoEvento;
import com.mycompany.persistencia.enums.TurnoEvento;
import com.mycompany.persistencia.repository.CargoExtraRepository;
import com.mycompany.persistencia.repository.EventoRepository;
import com.mycompany.persistencia.repository.PagoRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ConsultarCobranzaUseCaseTest {

    static final LocalDate HOY = LocalDate.of(2026, 12, 10);
    static final LocalDate DESDE = LocalDate.of(2026, 12, 1);
    static final LocalDate HASTA = LocalDate.of(2026, 12, 31);

    @Mock EventoRepository eventoRepository;
    @Mock PagoRepository pagoRepository;
    @Mock CargoExtraRepository cargoExtraRepository;

    ConsultarCobranzaUseCase cobranza;
    List<Evento> eventos;
    List<Object[]> pagos;
    List<Object[]> cargos;

    @BeforeEach
    void setUp() {
        cobranza = new ConsultarCobranzaUseCase(eventoRepository, pagoRepository, cargoExtraRepository);
        eventos = new ArrayList<>();
        pagos = new ArrayList<>();
        cargos = new ArrayList<>();
        lenient().when(eventoRepository.findConClienteEntre(eq(DESDE), eq(HASTA), anyCollection())).thenReturn(eventos);
        lenient().when(pagoRepository.sumarPorCotizacion(anyCollection())).thenReturn(pagos);
        lenient().when(cargoExtraRepository.sumarPorEvento(anyCollection())).thenReturn(cargos);
    }

    /** Evento con su cotización (mismo id) y cliente. */
    Evento evento(long id, LocalDate fecha, TurnoEvento turno, EstadoEvento estado, double total) {
        Cliente cliente = new Cliente();
        cliente.setNombre("Cliente " + id);
        cliente.setTelefono("644000000" + id);
        Cotizacion c = new Cotizacion();
        c.setId(id);
        c.setFolio("COT-" + id);
        c.setTotal(total);
        c.setCliente(cliente);
        Evento e = new Evento();
        e.setId(id);
        e.setFecha(fecha);
        e.setTurno(turno);
        e.setHoraInicio(turno == TurnoEvento.MATUTINO ? LocalTime.of(10, 0) : LocalTime.of(16, 0));
        e.setEstado(estado);
        e.setNombreFestejado("Festejado " + id);
        e.setCotizacion(c);
        eventos.add(e);
        return e;
    }

    void pago(long cotizacionId, double total) {
        pagos.add(new Object[] {cotizacionId, total});
    }

    void cargo(long eventoId, double total) {
        cargos.add(new Object[] {eventoId, total});
    }

    CobranzaEventoDTO unico() {
        List<CobranzaEventoDTO> r = cobranza.porRango(DESDE, HASTA, HOY);
        assertThat(r).hasSize(1);
        return r.get(0);
    }

    @Test
    void calculaElSaldoConPagosYCargosExtra() {
        evento(1, LocalDate.of(2026, 12, 20), TurnoEvento.VESPERTINO, EstadoEvento.CONFIRMADO, 15000);
        pago(1, 5000);
        cargo(1, 1200);

        CobranzaEventoDTO dto = unico();

        assertThat(dto.getGranTotal()).isEqualTo(16200);
        assertThat(dto.getTotalPagado()).isEqualTo(5000);
        assertThat(dto.getSaldoPendiente()).isEqualTo(11200);
        assertThat(dto.getClienteNombre()).isEqualTo("Cliente 1");
        assertThat(dto.getNombreFestejado()).isEqualTo("Festejado 1");
        assertThat(dto.getTurno()).isEqualTo("VESPERTINO");
    }

    @Test
    void sinPagosDebeTodo() {
        evento(1, LocalDate.of(2026, 12, 20), TurnoEvento.MATUTINO, EstadoEvento.CONFIRMADO, 9800);

        assertThat(unico().getSaldoPendiente()).isEqualTo(9800);
    }

    @Test
    void pagadoCompletoEsVerdeAunqueYaPasoLaFechaLimite() {
        evento(1, LocalDate.of(2026, 12, 12), TurnoEvento.MATUTINO, EstadoEvento.CONFIRMADO, 9800);
        pago(1, 9800);

        CobranzaEventoDTO dto = unico();

        assertThat(dto.getEstadoCobro()).isEqualTo(EstadoCobro.PAGADO);
        assertThat(dto.getSaldoPendiente()).isZero();
    }

    @Test
    void debeLiquidarUnaSemanaAntes() {
        evento(1, LocalDate.of(2026, 12, 20), TurnoEvento.MATUTINO, EstadoEvento.CONFIRMADO, 9800);

        CobranzaEventoDTO dto = unico();

        assertThat(dto.getFechaLimitePago()).isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(dto.getEstadoCobro()).isEqualTo(EstadoCobro.EN_PLAZO);
    }

    @Test
    void elMismoDiaDeLaFechaLimiteTodaviaEstaEnPlazo() {
        evento(1, HOY.plusDays(ConsultarCobranzaUseCase.DIAS_PARA_LIQUIDAR),
                TurnoEvento.MATUTINO, EstadoEvento.CONFIRMADO, 9800);

        assertThat(unico().getEstadoCobro()).isEqualTo(EstadoCobro.EN_PLAZO);
    }

    @Test
    void despuesDeLaFechaLimiteYConSaldoEstaVencido() {
        // Faltan 6 días: ya debió liquidar.
        evento(1, HOY.plusDays(6), TurnoEvento.MATUTINO, EstadoEvento.CONFIRMADO, 9800);
        pago(1, 3000);

        assertThat(unico().getEstadoCobro()).isEqualTo(EstadoCobro.VENCIDO);
    }

    @Test
    void unEventoYaRealizadoQueSigueDebiendoEstaVencido() {
        evento(1, LocalDate.of(2026, 12, 5), TurnoEvento.VESPERTINO, EstadoEvento.FINALIZADO, 9800);
        pago(1, 4900);

        assertThat(unico().getEstadoCobro()).isEqualTo(EstadoCobro.VENCIDO);
    }

    @Test
    void dosEventosElMismoDiaSalenCadaUnoConSuSaldo() {
        LocalDate dia = LocalDate.of(2026, 12, 19);
        evento(1, dia, TurnoEvento.MATUTINO, EstadoEvento.CONFIRMADO, 10000);
        evento(2, dia, TurnoEvento.VESPERTINO, EstadoEvento.CONFIRMADO, 20000);
        pago(1, 10000);
        pago(2, 5000);

        List<CobranzaEventoDTO> r = cobranza.porRango(DESDE, HASTA, HOY);

        assertThat(r).extracting(CobranzaEventoDTO::getEventoId).containsExactly(1L, 2L);
        assertThat(r).extracting(CobranzaEventoDTO::getEstadoCobro)
                .containsExactly(EstadoCobro.PAGADO, EstadoCobro.EN_PLAZO);
        assertThat(r.get(1).getSaldoPendiente()).isEqualTo(15000);
    }

    @Test
    void unRedondeoDeCentavosCuentaComoPagado() {
        evento(1, LocalDate.of(2026, 12, 20), TurnoEvento.MATUTINO, EstadoEvento.CONFIRMADO, 100.0);
        pago(1, 99.999);

        assertThat(unico().getEstadoCobro()).isEqualTo(EstadoCobro.PAGADO);
    }

    @Test
    void sinEventosNoConsultaPagosNiCargos() {
        assertThat(cobranza.porRango(DESDE, HASTA, HOY)).isEmpty();

        verify(pagoRepository, never()).sumarPorCotizacion(any());
        verify(cargoExtraRepository, never()).sumarPorEvento(any());
    }

    @Test
    void soloPideLosEventosVendidosQueSiguenEnPie() {
        // Ni borradores ni cancelados (con anticipación o tarde): a esos ya no se les cobra.
        cobranza.porRango(DESDE, HASTA, HOY);

        verify(eventoRepository).findConClienteEntre(DESDE, HASTA, List.of(
                EstadoEvento.CONFIRMADO, EstadoEvento.EN_CURSO, EstadoEvento.FINALIZADO));
    }

    @Test
    void rechazaUnRangoAlReves() {
        assertThatThrownBy(() -> cobranza.porRango(HASTA, DESDE, HOY))
                .isInstanceOf(CotizacionException.class).hasMessageContaining("anterior");
        verify(eventoRepository, never()).findConClienteEntre(any(), any(), anyCollection());
    }

}
