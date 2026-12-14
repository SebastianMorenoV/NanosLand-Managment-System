package com.mycompany.common.dtos;

import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@NoArgsConstructor
public class EstadoCuentaDTO {
    // Info del Evento
    private Long eventoId;
    private String clienteNombre;
    private String folioCotizacion;
    private String fechaEventoFormateada;
    private String estadoEvento;
    /**
     * El evento se canceló: el cliente pierde lo que pagó y no se le cobra el resto,
     * así que su saldo pendiente es cero.
     */
    private boolean cancelado;

    // Desglose Financiero
    private double precioPaqueteBase;
    private String nombrePaqueteBase;
    /** Descuento que tuvo el paquete al cotizar (nombre nulo y monto 0 si no tuvo). */
    private String descuentoPaqueteNombre;
    private double descuentoPaqueteMonto;
    /** Precio de catálogo del paquete antes del descuento. */
    private double precioListaPaquete;
    
    private List<ServicioExtraDTO> serviciosExtrasOriginales;
    private double totalServiciosExtrasOriginales;

    /** Servicios incluidos del paquete que se cambiaron por otros, con la diferencia que se cobra. */
    private List<MejoraServicioDTO> mejoras;
    private double totalMejoras;

    /** Descuento especial de la cotización, p. ej. "Conocido de la familia (10 %)"; nulo si no tiene. */
    private String descuentoEspecialDescripcion;
    private double descuentoEspecialMonto;

    private List<CargoExtraDTO> cargosExtras;
    private double totalCargosExtras;
    
    private List<PagoDTO> pagosRealizados;
    
    // Totales Consolidados
    private double granTotal; // Paquete + Servicios Extras + Mejoras − Descuento especial + Cargos Extras
    private double totalPagado; // Suma de todos los pagos
    private double saldoPendiente; // granTotal - totalPagado
}
