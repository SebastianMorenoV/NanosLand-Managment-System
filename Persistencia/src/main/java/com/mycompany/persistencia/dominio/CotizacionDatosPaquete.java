package com.mycompany.persistencia.dominio;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalTime;

/**
 * Hora de llegada y especificaciones de un servicio que incluye el paquete (o de la comida),
 * capturadas en la cotización como las de los extras: «payasita a las 4:00», «bollitos de
 * chocolate». Pasan a la logística del evento, al pedido de la semana y al contrato.
 * <p>
 * Va por el servicio que incluía el paquete ({@code servicioId}): si después ese servicio se
 * cambia por una mejora (la payasita de 3 horas), la hora y lo pedido siguen valiendo para la
 * mejora. La comida va por su servicio de comida.
 */
@Entity
@Table(name = "cotizacion_datos_paquete")
@Getter
@Setter
@ToString
@NoArgsConstructor
public class CotizacionDatosPaquete {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cotizacion_id", nullable = false)
    private Cotizacion cotizacion;

    /** Servicio que incluye el paquete (sin la mejora), o la comida. */
    @Column(name = "servicio_id", nullable = false)
    private Long servicioId;

    @Column(name = "hora_llegada")
    private LocalTime horaLlegada;

    @Column(length = 500)
    private String especificaciones;
}
