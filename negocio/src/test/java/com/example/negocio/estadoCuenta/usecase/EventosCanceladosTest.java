package com.example.negocio.estadoCuenta.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.CargoExtraDTO;
import com.mycompany.common.dtos.EstadoCuentaDTO;
import com.mycompany.persistencia.dominio.Cliente;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.dominio.Pago;
import com.mycompany.persistencia.enums.EstadoEvento;
import com.mycompany.persistencia.repository.CargoExtraRepository;
import com.mycompany.persistencia.repository.EventoRepository;
import com.mycompany.persistencia.repository.PagoRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Regla del negocio: al cancelar un evento el cliente pierde lo que ya pagó y no se le
 * cobra el resto; la fecha queda libre para ofrecerla a otro cliente.
 */
@ExtendWith(MockitoExtension.class)
class EventosCanceladosTest {

    @Mock EventoRepository eventoRepository;
    @Mock PagoRepository pagoRepository;
    @Mock CargoExtraRepository cargoExtraRepository;

    ConsultarEstadoCuentaUseCase estadoCuenta;
    RegistrarCargoExtraUseCase cargoExtra;

    @BeforeEach
    void setUp() {
        estadoCuenta = new ConsultarEstadoCuentaUseCase(eventoRepository, pagoRepository, cargoExtraRepository);
        cargoExtra = new RegistrarCargoExtraUseCase(cargoExtraRepository, eventoRepository);
        lenient().when(cargoExtraRepository.findByEventoId(any())).thenReturn(List.of());
    }

    Evento evento(long id, EstadoEvento estado, double total) {
        Cliente cliente = new Cliente();
        cliente.setNombre("Cliente " + id);
        Cotizacion c = new Cotizacion();
        c.setId(id);
        c.setFolio("COT-" + id);
        c.setTotal(total);
        c.setCliente(cliente);
        c.setServiciosExtra(new ArrayList<>());
        Evento e = new Evento();
        e.setId(id);
        e.setFecha(LocalDate.of(2026, 12, 20));
        e.setEstado(estado);
        e.setCotizacion(c);
        lenient().when(eventoRepository.findById(id)).thenReturn(Optional.of(e));
        return e;
    }

    void pagos(long cotizacionId, double... montos) {
        List<Pago> lista = new ArrayList<>();
        for (double m : montos) {
            Pago p = new Pago();
            p.setCantidad(m);
            lista.add(p);
        }
        lenient().when(pagoRepository.findByCotizacionId(cotizacionId)).thenReturn(lista);
    }

    @Test
    void unCanceladoTardioYaNoDebeNada() {
        evento(1, EstadoEvento.CANCELADO_TARDIO, 15000);
        pagos(1, 3000);

        EstadoCuentaDTO dto = estadoCuenta.generarEstadoCuenta(1L);

        assertThat(dto.isCancelado()).isTrue();
        assertThat(dto.getTotalPagado()).isEqualTo(3000);
        assertThat(dto.getSaldoPendiente()).isZero();
    }

    @Test
    void unCanceladoConAnticipacionTampocoDebe() {
        evento(1, EstadoEvento.CANCELADO, 15000);
        pagos(1, 5000);

        EstadoCuentaDTO dto = estadoCuenta.generarEstadoCuenta(1L);

        assertThat(dto.isCancelado()).isTrue();
        assertThat(dto.getSaldoPendiente()).isZero();
    }

    @Test
    void unEventoVigenteSigueDebiendoLoQueFalta() {
        evento(1, EstadoEvento.CONFIRMADO, 15000);
        pagos(1, 3000);

        EstadoCuentaDTO dto = estadoCuenta.generarEstadoCuenta(1L);

        assertThat(dto.isCancelado()).isFalse();
        assertThat(dto.getSaldoPendiente()).isEqualTo(12000);
    }

    @Test
    void laListaSoloMuestraCanceladosQueDejaronDinero() {
        Evento vigente = evento(1, EstadoEvento.CONFIRMADO, 15000);
        Evento canceladoConPago = evento(2, EstadoEvento.CANCELADO, 15000);
        Evento canceladoSinPago = evento(3, EstadoEvento.CANCELADO, 15000);
        Evento tardioConPago = evento(4, EstadoEvento.CANCELADO_TARDIO, 15000);
        when(eventoRepository.findByEstadoIn(anyCollection()))
                .thenReturn(List.of(vigente, canceladoConPago, canceladoSinPago, tardioConPago));
        when(pagoRepository.findCotizacionIdsConPagos()).thenReturn(List.of(1L, 2L, 4L));

        assertThat(estadoCuenta.obtenerEventosCobranza())
                .containsExactly(vigente, canceladoConPago, tardioConPago);
    }

    @Test
    void noSeLeCobranCargosExtraAUnEventoCancelado() {
        evento(1, EstadoEvento.CANCELADO_TARDIO, 15000);
        CargoExtraDTO cargo = new CargoExtraDTO();
        cargo.setEventoId(1L);
        cargo.setDescripcion("Hora extra");
        cargo.setCantidad(1);
        cargo.setPrecioUnitario(1800);

        assertThatThrownBy(() -> cargoExtra.registrarCargo(cargo))
                .isInstanceOf(CotizacionException.class).hasMessageContaining("cancelado");
        verify(cargoExtraRepository, never()).save(any());
    }
}
