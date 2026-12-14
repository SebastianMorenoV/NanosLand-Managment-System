package com.example.negocio.estadoCuenta.usecase;

import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.CobranzaEventoDTO;
import com.mycompany.common.dtos.CobranzaEventoDTO.EstadoCobro;
import com.mycompany.persistencia.dominio.Cliente;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.enums.EstadoEvento;
import com.mycompany.persistencia.repository.CargoExtraRepository;
import com.mycompany.persistencia.repository.EventoRepository;
import com.mycompany.persistencia.repository.PagoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Calendario de cobranza: cuánto debe cada evento de un periodo y si ya se le pasó
 * la fecha para liquidar.
 * <p>
 * El cliente debe liquidar {@value #DIAS_PARA_LIQUIDAR} días antes del evento. Liquidar
 * después (incluso el mismo día) se permite, pero el evento se marca como atrasado.
 */
@Service
@RequiredArgsConstructor
public class ConsultarCobranzaUseCase {

    public static final int DIAS_PARA_LIQUIDAR = 7;

    /**
     * Solo los eventos vendidos que siguen en pie. Un borrador (TENTATIVO) todavía no es
     * una venta, y a un evento cancelado (con anticipación o tarde) ya no se le cobra:
     * su cotización queda cancelada y el sistema no admite más pagos.
     */
    private static final List<EstadoEvento> ESTADOS_COBRABLES = List.of(
            EstadoEvento.CONFIRMADO, EstadoEvento.EN_CURSO, EstadoEvento.FINALIZADO);

    private final EventoRepository eventoRepository;
    private final PagoRepository pagoRepository;
    private final CargoExtraRepository cargoExtraRepository;

    /** Eventos de {@code desde} a {@code hasta} (ambos incluidos), ordenados por fecha y hora. */
    @Transactional(readOnly = true)
    public List<CobranzaEventoDTO> porRango(LocalDate desde, LocalDate hasta) {
        return porRango(desde, hasta, LocalDate.now());
    }

    List<CobranzaEventoDTO> porRango(LocalDate desde, LocalDate hasta, LocalDate hoy) {
        if (desde == null || hasta == null) {
            throw new CotizacionException("Indica la fecha inicial y la final.");
        }
        if (hasta.isBefore(desde)) {
            throw new CotizacionException("La fecha final no puede ser anterior a la inicial.");
        }

        List<Evento> eventos = eventoRepository.findConClienteEntre(desde, hasta, ESTADOS_COBRABLES);
        if (eventos.isEmpty()) {
            return List.of();
        }

        Map<Long, Double> pagadoPorCotizacion = aMapa(pagoRepository.sumarPorCotizacion(
                eventos.stream().map(e -> e.getCotizacion().getId()).toList()));
        Map<Long, Double> cargosPorEvento = aMapa(cargoExtraRepository.sumarPorEvento(
                eventos.stream().map(Evento::getId).toList()));

        List<CobranzaEventoDTO> resultado = new ArrayList<>();
        for (Evento evento : eventos) {
            Cotizacion cotizacion = evento.getCotizacion();
            SaldoEvento saldo = SaldoEvento.de(
                    cotizacion.getTotal(),
                    cargosPorEvento.getOrDefault(evento.getId(), 0.0),
                    pagadoPorCotizacion.getOrDefault(cotizacion.getId(), 0.0));
            resultado.add(armar(evento, cotizacion, saldo, hoy));
        }
        return resultado;
    }

    private static CobranzaEventoDTO armar(Evento evento, Cotizacion cotizacion, SaldoEvento saldo, LocalDate hoy) {
        CobranzaEventoDTO dto = new CobranzaEventoDTO();
        dto.setEventoId(evento.getId());
        dto.setFecha(evento.getFecha());
        dto.setTurno(evento.getTurno() != null ? evento.getTurno().name() : null);
        dto.setHoraInicio(evento.getHoraInicio());
        dto.setEstadoEvento(evento.getEstado().name());
        dto.setFolioCotizacion(cotizacion.getFolio());
        dto.setNombreFestejado(evento.getNombreFestejado());
        Cliente cliente = cotizacion.getCliente();
        if (cliente != null) {
            dto.setClienteNombre(cliente.getNombre());
            dto.setClienteTelefono(cliente.getTelefono());
        }
        dto.setGranTotal(saldo.granTotal());
        dto.setTotalPagado(saldo.pagado());
        dto.setSaldoPendiente(saldo.liquidado() ? 0 : saldo.pendiente());
        dto.setFechaLimitePago(fechaLimitePago(evento.getFecha()));
        dto.setEstadoCobro(clasificar(saldo, evento.getFecha(), hoy));
        return dto;
    }

    /** Último día para liquidar un evento sin que se considere atrasado. */
    public static LocalDate fechaLimitePago(LocalDate fechaEvento) {
        return fechaEvento == null ? null : fechaEvento.minusDays(DIAS_PARA_LIQUIDAR);
    }

    static EstadoCobro clasificar(SaldoEvento saldo, LocalDate fechaEvento, LocalDate hoy) {
        if (saldo.liquidado()) {
            return EstadoCobro.PAGADO;
        }
        LocalDate limite = fechaLimitePago(fechaEvento);
        return limite != null && hoy.isAfter(limite) ? EstadoCobro.VENCIDO : EstadoCobro.EN_PLAZO;
    }

    /** Convierte los renglones {id, suma} de una consulta agrupada en un mapa id → suma. */
    private static Map<Long, Double> aMapa(Collection<Object[]> renglones) {
        Map<Long, Double> mapa = new HashMap<>();
        for (Object[] r : renglones) {
            if (r[0] != null) {
                mapa.put((Long) r[0], ((Number) Objects.requireNonNullElse(r[1], 0)).doubleValue());
            }
        }
        return mapa;
    }
}
