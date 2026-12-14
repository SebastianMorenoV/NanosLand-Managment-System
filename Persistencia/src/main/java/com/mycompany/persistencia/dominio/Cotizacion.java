/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.persistencia.dominio;

import com.mycompany.persistencia.enums.EstadoCotizacion;
import com.mycompany.persistencia.enums.TipoDescuento;
import com.mycompany.persistencia.enums.TurnoEvento;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.ToString;

@Entity
@Table(name = "cotizaciones")
// Sin @Data: su equals/hashCode por valor recorre las relaciones (ciclos entre
// Cotizacion y Evento, y carga perezosa fuera de transacción).
@Getter
@Setter
@ToString
@NoArgsConstructor
public class Cotizacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String folio;

    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    private double total;
    private String notas;

    @Enumerated(EnumType.STRING)
    private EstadoCotizacion estado;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "paquete_id")
    private Paquete paquete;

    /** Comida elegida, solo en paquetes con tabla de precios (servicio de categoría COMIDA). */
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comida_id")
    private Servicio comida;

    /** Número de personas elegido (uno de los rangos de la tabla), solo en paquetes con tabla de precios. */
    private Integer personas;

    /**
     * Precio pactado del paquete. Se calcula al crear la cotización y no cambia aunque
     * después cambie el catálogo, salvo que se elija otro paquete, comida o número de personas.
     * Nulo solo en cotizaciones de antes de este campo, hasta que la corrección al arrancar lo llena.
     */
    @Column(name = "precio_paquete")
    private Double precioPaquete;

    /**
     * Precio de catálogo del paquete antes del descuento, tal como estaba al cotizar.
     * Nulo en cotizaciones de antes de los descuentos (su precio de lista es {@link #precioPaquete}).
     */
    @Column(name = "precio_lista")
    private Double precioLista;

    /** Nombre del descuento aplicado al paquete, como se llamaba al cotizar. Nulo si no tuvo descuento. */
    @Column(name = "descuento_nombre")
    private String descuentoNombre;

    /** Pesos que se descontaron al paquete: {@code precioLista - precioPaquete}. Nulo o 0 si no tuvo descuento. */
    @Column(name = "descuento_monto")
    private Double descuentoMonto;

    @ToString.Exclude
    @OneToOne(mappedBy = "cotizacion", cascade = CascadeType.ALL, orphanRemoval = true)
    private Evento evento;

    @ToString.Exclude
    @OneToMany(mappedBy = "cotizacion", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DetalleCotizacion> serviciosExtra;

    // ── Copia del paquete al cotizar ─────────────────────────────────────────
    // Lo que incluía el paquete cuando se vendió, para que la cotización no dependa de que el
    // paquete siga igual en el catálogo. Se guarda al crear la cotización y se renueva solo si
    // se elige otro paquete, comida o personas (igual que el precio pactado). Todo es opcional:
    // las cotizaciones de antes de esta copia la reciben al arrancar si siguen abiertas; mientras
    // no la tengan, se usa el paquete del catálogo, como antes.

    /** Nombre del paquete al cotizar. Si no es nulo, la cotización tiene su copia del paquete. */
    @Column(name = "paquete_nombre")
    private String paqueteNombre;

    /** Descripción del paquete al cotizar (lo que dice el contrato en «Su renta o paquete incluye»). */
    @Column(name = "paquete_descripcion", length = 2000)
    private String paqueteDescripcion;

    /** Servicios que incluía el paquete al cotizar, con su cantidad. */
    @ToString.Exclude
    @OneToMany(mappedBy = "cotizacion", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CotizacionServicioIncluido> serviciosIncluidos = new ArrayList<>();

    /** Hora de llegada y especificaciones de lo que incluye el paquete (y de la comida). */
    @ToString.Exclude
    @OneToMany(mappedBy = "cotizacion", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CotizacionDatosPaquete> datosPaquete = new ArrayList<>();

    /** Indica si la cotización ya guarda su copia del paquete. */
    public boolean tieneCopiaDelPaquete() {
        return paqueteNombre != null;
    }

    // ── Ajustes negociados con el cliente ────────────────────────────────────

    /** Servicios incluidos del paquete que se cambiaron por otros, cobrando la diferencia. */
    @ToString.Exclude
    @OneToMany(mappedBy = "cotizacion", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CotizacionMejora> mejoras = new ArrayList<>();

    // Descuento especial: uno puntual que da quien cotiza (p. ej. a un conocido), aparte de los
    // descuentos automáticos por fecha. Se aplica al subtotal (paquete ya con su descuento, extras
    // y mejoras). Todo es opcional: nulo si la cotización no lo tiene.

    /** Por qué se dio el descuento especial (p. ej. «Conocido de la familia»). */
    @Column(name = "descuento_especial_motivo")
    private String descuentoEspecialMotivo;

    /** Porcentaje o monto fijo. */
    @Enumerated(EnumType.STRING)
    @Column(name = "descuento_especial_tipo", length = 20)
    private TipoDescuento descuentoEspecialTipo;

    /** El porcentaje (10 = 10 %) o los pesos que se capturaron. */
    @Column(name = "descuento_especial_valor")
    private Double descuentoEspecialValor;

    /** Pesos que se descontaron con el descuento especial, calculados al guardar. */
    @Column(name = "descuento_especial_monto")
    private Double descuentoEspecialMonto;

    /** Indica si la cotización lleva un descuento especial. */
    public boolean tieneDescuentoEspecial() {
        return descuentoEspecialTipo != null && descuentoEspecialMonto != null && descuentoEspecialMonto > 0;
    }
}