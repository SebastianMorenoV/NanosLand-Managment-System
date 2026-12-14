package com.mycompany.common.dtos;

import com.mycompany.persistencia.enums.EstadoCotizacion;
import com.mycompany.persistencia.enums.TipoDescuento;
import com.mycompany.persistencia.enums.TurnoEvento;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 *
 * @author skyro
 */
@Data
@NoArgsConstructor
public class CotizacionDTO {
    private Long id;
    private String folio;
    private LocalDate fecha;
    private Long clienteId;
    private String nombreCliente;
    private String nombreFestejado;
    /** Años que cumple el festejado; nulo si no se capturó. */
    private Integer edadFestejado;
    private double total;
    private String notas;
    private EstadoCotizacion estado;
    private TurnoEvento turno;
    /** Horario real del evento (el que sale en el contrato). */
    private LocalTime horaInicio;
    private LocalTime horaFin;
    private Long paqueteId;
    private String nombrePaquete;
    /**
     * Solo de salida: descripción del paquete como se vendió (la copia que guarda la cotización;
     * "" si el paquete no tenía descripción). Nula si la cotización no tiene copia del paquete.
     */
    private String paqueteDescripcion;
    /** Comida elegida (paquetes con tabla de precios). */
    private Long comidaId;
    private String comidaNombre;
    /** Rango de personas elegido (paquetes con tabla de precios). */
    private Integer personas;
    /** Precio pactado del paquete. Solo de salida: el servidor lo calcula y no lo toma del DTO. */
    private Double precioPaquete;
    /** Solo de salida: precio de catálogo del paquete antes del descuento (nulo en cotizaciones antiguas). */
    private Double precioLista;
    /** Solo de salida: nombre del descuento aplicado al paquete, o nulo. */
    private String descuentoNombre;
    /** Solo de salida: pesos descontados al paquete, o nulo. */
    private Double descuentoMonto;
    private String tematica;
    private Long usuarioId;
    private List<DetalleCotizacionDTO> detalles;
    /**
     * Solo de salida: servicios que incluía el paquete como se vendió (la copia que guarda la
     * cotización), sin las mejoras. Nula si la cotización no tiene copia del paquete.
     */
    private List<PaqueteServicioDTO> serviciosIncluidos;
    /** Servicios incluidos del paquete que se cambiaron por otros, cobrando la diferencia. */
    private List<MejoraServicioDTO> mejoras;
    /**
     * Hora de llegada y especificaciones de lo que incluye el paquete (y de la comida). Al modificar,
     * nula conserva las que tenía.
     */
    private List<DatosServicioPaqueteDTO> datosPaquete;
    /** Descuento especial (puntual): motivo, tipo y valor capturados; todos nulos si no lleva. */
    private String descuentoEspecialMotivo;
    private TipoDescuento descuentoEspecialTipo;
    private Double descuentoEspecialValor;
    /** Solo de salida: pesos que descontó el descuento especial, o nulo. */
    private Double descuentoEspecialMonto;

    /** El festejado con su edad, por ejemplo "Sofía (5 años)". */
    public String getFestejadoTexto() {
        return com.mycompany.common.util.Festejado.texto(nombreFestejado, edadFestejado);
    }
}
