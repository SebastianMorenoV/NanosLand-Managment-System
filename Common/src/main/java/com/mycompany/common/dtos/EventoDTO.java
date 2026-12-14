/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.common.dtos;

import com.mycompany.persistencia.enums.TurnoEvento;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 *
 * @author skyro
 */
@Data
@NoArgsConstructor
public class EventoDTO {
    private Long id;
    private LocalDate fecha;
    private LocalTime horaInicio;
    private LocalTime horaFin;
    private TurnoEvento turno;
    private String nombreFestejado;
    /** Años que cumple el festejado; nulo si no se capturó. */
    private Integer edadFestejado;
    private String tematica;
    private String notas;
    private Long cotizacionId;
    private String folioCotizacion;
    private String clienteNombre;
    /** Solo el nombre del paquete (los reportes agrupan por él). */
    private String paqueteNombre;
    private String comidaNombre;
    private Integer personas;
    /** Paquete con su comida y personas para mostrar, p. ej. "Paquete Full · Barbacoa · 100 personas". */
    private String paqueteDetalle;
    private com.mycompany.persistencia.enums.EstadoEvento estadoEvento;
    private double totalCotizacion;
    private double totalCargosExtras;

    /** El festejado con su edad, por ejemplo "Sofía (5 años)". */
    public String getFestejadoTexto() {
        return com.mycompany.common.util.Festejado.texto(nombreFestejado, edadFestejado);
    }
}
