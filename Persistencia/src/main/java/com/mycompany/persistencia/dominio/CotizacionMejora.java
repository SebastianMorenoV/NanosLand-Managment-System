package com.mycompany.persistencia.dominio;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * Mejora a un servicio que incluye el paquete, negociada con el cliente: en lugar del servicio
 * incluido se entrega otro (p. ej. la payasita de 2 horas por la de 3 horas con pintacaritas) y se
 * cobra solo la diferencia que se acordó. La logística del evento lleva el servicio mejorado.
 */
@Entity
@Table(name = "cotizacion_mejoras")
// Sin @Data: su equals/hashCode por valor recorrería la cotización.
@Getter
@Setter
@ToString
@NoArgsConstructor
public class CotizacionMejora {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cotizacion_id", nullable = false)
    private Cotizacion cotizacion;

    /** Servicio incluido en el paquete que se cambia. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "servicio_original_id")
    private Servicio servicioOriginal;

    /** Nombre del servicio incluido como se llamaba al mejorarlo. */
    @Column(name = "nombre_original", nullable = false)
    private String nombreOriginal;

    /** Servicio que se entrega en su lugar. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "servicio_mejora_id")
    private Servicio servicioMejora;

    /** Nombre del servicio que se entrega, como se llamaba al mejorarlo. */
    @Column(name = "nombre_mejora", nullable = false)
    private String nombreMejora;

    /** Lo que se cobra por la mejora: la diferencia que se acordó con el cliente (puede ser 0). */
    @Column(nullable = false)
    private double precio;
}
