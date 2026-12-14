package com.example.negocio.cotizacion.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import com.example.negocio.logistica.usecase.GenerarLogisticaEventoUseCase;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.dominio.Pago;
import com.mycompany.persistencia.enums.EstadoCotizacion;
import com.mycompany.persistencia.enums.EstadoEvento;
import com.mycompany.persistencia.repository.CotizacionRepository;
import com.mycompany.persistencia.repository.EventoRepository;
import com.mycompany.persistencia.repository.PagoRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** El saldo que muestra el panel de pagos: una cotización cancelada ya no debe nada. */
@ExtendWith(MockitoExtension.class)
class SaldoCotizacionCanceladaTest {

    @Mock CotizacionRepository cotizacionRepository;
    @Mock PagoRepository pagoRepository;
    @Mock EventoRepository eventoRepository;

    RegistrarAnticipoUseCase anticipos;
    Cotizacion cotizacion;
    Evento evento;

    @BeforeEach
    void setUp() {
        anticipos = new RegistrarAnticipoUseCase(cotizacionRepository, pagoRepository, eventoRepository,
                new GenerarLogisticaEventoUseCase());
        cotizacion = new Cotizacion();
        cotizacion.setId(1L);
        cotizacion.setTotal(23400);
        cotizacion.setEstado(EstadoCotizacion.VIGENTE);
        evento = new Evento();
        evento.setEstado(EstadoEvento.CONFIRMADO);
        evento.setCargosExtras(new ArrayList<>());
        evento.setCotizacion(cotizacion);
        cotizacion.setEvento(evento);
        when(cotizacionRepository.findById(1L)).thenReturn(Optional.of(cotizacion));
        Pago pago = new Pago();
        pago.setCantidad(3000);
        lenient().when(pagoRepository.findByCotizacionId(1L)).thenReturn(List.of(pago));
    }

    @Test
    void unaVigenteDebeElResto() {
        assertThat(anticipos.obtenerSaldoPendiente(1L)).isEqualTo(20400);
    }

    @Test
    void unaCanceladaNoDebeNada() {
        cotizacion.setEstado(EstadoCotizacion.CANCELADA);
        evento.setEstado(EstadoEvento.CANCELADO);

        assertThat(anticipos.obtenerSaldoPendiente(1L)).isZero();
    }

    @Test
    void unaCanceladaTardeTampocoDebeNada() {
        cotizacion.setEstado(EstadoCotizacion.CANCELADA);
        evento.setEstado(EstadoEvento.CANCELADO_TARDIO);

        assertThat(anticipos.obtenerSaldoPendiente(1L)).isZero();
    }

    @Test
    void conElEventoCanceladoTampocoDebeNada() {
        evento.setEstado(EstadoEvento.CANCELADO);

        assertThat(anticipos.obtenerSaldoPendiente(1L)).isZero();
    }
}
