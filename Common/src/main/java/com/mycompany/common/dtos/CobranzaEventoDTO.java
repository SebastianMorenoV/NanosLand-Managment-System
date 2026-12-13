package com.mycompany.common.dtos;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Lo que debe un evento, para el calendario de cobranza: un renglón por evento.
 */
@Data
@NoArgsConstructor
public class CobranzaEventoDTO {

    /** En qué va el cobro de un evento; decide el color con que se muestra. */
    public enum EstadoCobro {
        /** Ya no debe nada. */
        PAGADO,
        /** Debe, pero todavía no llega la fecha límite para liquidar. */
        EN_PLAZO,
        /** Ya pasó la fecha límite para liquidar y sigue debiendo. */
        VENCIDO
    }

    private Long eventoId;
    private LocalDate fecha;
    /** MATUTINO o VESPERTINO. */
    private String turno;
    private LocalTime horaInicio;
    private String estadoEvento;

    private String folioCotizacion;
    private String clienteNombre;
    private String clienteTelefono;
    private String nombreFestejado;

    private double granTotal;
    private double totalPagado;
    private double saldoPendiente;

    /** Último día para liquidar sin que se considere atrasado. */
    private LocalDate fechaLimitePago;
    private EstadoCobro estadoCobro;
}
