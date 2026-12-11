package com.example.negocio.cotizacion.usecase;

import com.example.negocio.precio.DescuentoEspecial;
import com.example.negocio.precio.Dinero;
import com.mycompany.persistencia.enums.TipoDescuento;

/**
 * Total de una cotización: el paquete (ya con su descuento por fecha), los servicios extra y las
 * mejoras al paquete forman el subtotal, al que se le resta el descuento especial. Es la única
 * regla del total: la usan la pantalla mientras se captura y los casos de uso al guardar.
 *
 * @param subtotal          paquete + extras + mejoras
 * @param descuentoEspecial pesos que descuenta el descuento especial (0 si no lleva)
 * @param total             subtotal − descuento especial
 */
public record TotalCotizacion(double subtotal, double descuentoEspecial, double total) {

    public static TotalCotizacion de(double precioPaquete, double extras, double mejoras,
                                     TipoDescuento tipoDescuento, Double valorDescuento) {
        double subtotal = Dinero.aCentavos(precioPaquete + extras + mejoras);
        double descuento = DescuentoEspecial.monto(tipoDescuento, valorDescuento, subtotal);
        return new TotalCotizacion(subtotal, descuento, Dinero.aCentavos(subtotal - descuento));
    }
}
