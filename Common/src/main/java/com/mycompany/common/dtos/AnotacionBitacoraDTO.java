package com.mycompany.common.dtos;

import com.mycompany.persistencia.enums.EstadoEvento;
import com.mycompany.persistencia.enums.EtiquetaBitacora;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Anotación de la bitácora de eventos, con los datos del evento al que pertenece. */
@Data
@NoArgsConstructor
public class AnotacionBitacoraDTO {

    private static final String[] MESES = {"ene", "feb", "mar", "abr", "may", "jun",
        "jul", "ago", "sep", "oct", "nov", "dic"};

    private Long id;
    private String texto;
    private EtiquetaBitacora etiqueta;
    private Long autorId;
    /** Nombre corto de quien la escribió (su correo sin el dominio); nulo si se eliminó el usuario. */
    private String autorNombre;
    private LocalDateTime fechaHora;
    private LocalDateTime fechaEdicion;

    // Datos del evento al que pertenece
    private Long cotizacionId;
    private String folio;
    private Long clienteId;
    private String clienteNombre;
    private String nombreFestejado;
    /** Nula si el evento ya no existe (se eliminó el borrador de la cotización). */
    private LocalDate fechaEvento;
    private EstadoEvento estadoEvento;
    private boolean cotizacionEliminada;

    public String getAutorTexto() {
        return autorNombre != null ? autorNombre : "Usuario eliminado";
    }

    /** Fecha y hora en que se escribió, por ejemplo "13 dic 2026, 9:40 pm". */
    public String getFechaHoraTexto() {
        if (fechaHora == null) {
            return "";
        }
        return fechaTexto(fechaHora.toLocalDate()) + ", "
                + ReporteLogisticaSemanalDTO.horaTexto(fechaHora.toLocalTime());
    }

    /** Qué evento es, por ejemplo "Fiesta de Lucía · 14 dic 2026". */
    public String getEventoTexto() {
        if (fechaEvento == null && cotizacionEliminada) {
            return describirEvento(nombreFestejado, clienteNombre, null).replace(" · sin fecha", "")
                    + " · cotización eliminada";
        }
        return describirEvento(nombreFestejado, clienteNombre, fechaEvento);
    }

    /** "Fiesta de Lucía · 14 mar 2026"; sin festejado, "Evento de Patricia Soto · ...". */
    public static String describirEvento(String nombreFestejado, String clienteNombre, LocalDate fecha) {
        String quien = tieneTexto(nombreFestejado) ? "Fiesta de " + nombreFestejado.trim()
                : "Evento de " + (tieneTexto(clienteNombre) ? clienteNombre.trim() : "cliente sin nombre");
        return quien + " · " + (fecha != null ? fechaTexto(fecha) : "sin fecha");
    }

    public static String fechaTexto(LocalDate fecha) {
        if (fecha == null) {
            return "";
        }
        return fecha.getDayOfMonth() + " " + MESES[fecha.getMonthValue() - 1] + " " + fecha.getYear();
    }

    private static boolean tieneTexto(String valor) {
        return valor != null && !valor.isBlank();
    }
}
