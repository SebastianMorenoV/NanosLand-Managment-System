package com.example.negocio.precio;

import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.util.DescripcionDescuento;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.enums.TipoDescuento;

/**
 * Descuento especial de una cotización: uno puntual que da quien cotiza (p. ej. a un conocido),
 * aparte de los descuentos automáticos por fecha, que solo rebajan el paquete. Este se aplica al
 * subtotal de la cotización (paquete ya con su descuento, extras y mejoras), por porcentaje o por
 * monto fijo, y siempre lleva un motivo.
 */
public final class DescuentoEspecial {

    /** Largo máximo del motivo (la columna es VARCHAR 255). */
    public static final int MOTIVO_MAXIMO = 255;

    private DescuentoEspecial() {
    }

    /**
     * Pesos que descuenta del subtotal, redondeados a centavos; 0 si no hay descuento. Nunca más
     * que el subtotal, por si este bajó después de capturar un monto fijo (eso lo rechaza
     * {@link #validar} al guardar).
     */
    public static double monto(TipoDescuento tipo, Double valor, double subtotal) {
        if (tipo == null || valor == null || valor <= 0 || subtotal <= 0) {
            return 0;
        }
        double monto = tipo == TipoDescuento.PORCENTAJE ? subtotal * valor / 100.0 : valor;
        return Dinero.aCentavos(Math.min(monto, subtotal));
    }

    /** Indica si se capturó algo del descuento especial (aunque esté incompleto). */
    public static boolean capturado(String motivo, TipoDescuento tipo, Double valor) {
        return tipo != null || valor != null || (motivo != null && !motivo.isBlank());
    }

    /**
     * Revisa el descuento capturado contra el subtotal de la cotización. Sin descuento no hay nada
     * que revisar. No puede dejar la cotización en $0, porque entonces no habría anticipo con el
     * cual confirmarla.
     *
     * @throws CotizacionException si falta el motivo, el tipo o el valor, o si rebaja de más
     */
    public static void validar(String motivo, TipoDescuento tipo, Double valor, double subtotal) {
        if (!capturado(motivo, tipo, valor)) {
            return;
        }
        if (tipo == null) {
            throw new CotizacionException("Elija si el descuento especial es por porcentaje o por monto fijo.");
        }
        if (valor == null || !Double.isFinite(valor) || valor <= 0) {
            throw new CotizacionException("Escriba de cuánto es el descuento especial.");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new CotizacionException("Escriba el motivo del descuento especial (p. ej. «Conocido de la familia»).");
        }
        if (motivo.trim().length() > MOTIVO_MAXIMO) {
            throw new CotizacionException("El motivo del descuento especial es demasiado largo (máximo "
                    + MOTIVO_MAXIMO + " caracteres).");
        }
        if (tipo == TipoDescuento.PORCENTAJE && valor > 100) {
            throw new CotizacionException("El descuento especial no puede pasar del 100 %.");
        }
        if (tipo == TipoDescuento.MONTO_FIJO && Dinero.aCentavos(valor) > Dinero.aCentavos(subtotal)) {
            throw new CotizacionException(String.format(
                    "El descuento especial ($%,.2f) es mayor que el total de la cotización ($%,.2f).", valor, subtotal));
        }
        // Una cotización en $0 no se puede confirmar: la fecha se aparta al registrar el anticipo.
        if (subtotal > 0 && monto(tipo, valor, subtotal) >= Dinero.aCentavos(subtotal)) {
            throw new CotizacionException("El descuento especial no puede dejar la cotización en $0: "
                    + "la fecha se aparta al registrar el anticipo.");
        }
    }

    /** Guarda en la cotización el descuento capturado y lo que descontó (todo nulo si no lleva). */
    public static void guardarEn(Cotizacion cotizacion, String motivo, TipoDescuento tipo, Double valor, double monto) {
        boolean lleva = capturado(motivo, tipo, valor);
        cotizacion.setDescuentoEspecialMotivo(lleva && motivo != null ? motivo.trim() : null);
        cotizacion.setDescuentoEspecialTipo(lleva ? tipo : null);
        cotizacion.setDescuentoEspecialValor(lleva ? valor : null);
        cotizacion.setDescuentoEspecialMonto(lleva ? monto : null);
    }

    /**
     * Cómo se muestra en el contrato, el comprobante y el estado de cuenta: el motivo y, si es por
     * porcentaje, cuánto (p. ej. "Conocido de la familia (10%)"). Nulo si la cotización no lo lleva.
     */
    public static String descripcion(Cotizacion cotizacion) {
        if (!cotizacion.tieneDescuentoEspecial()) {
            return null;
        }
        String motivo = cotizacion.getDescuentoEspecialMotivo() != null ? cotizacion.getDescuentoEspecialMotivo() : "Descuento especial";
        if (cotizacion.getDescuentoEspecialTipo() == TipoDescuento.PORCENTAJE && cotizacion.getDescuentoEspecialValor() != null) {
            return motivo + " (" + DescripcionDescuento.valor(TipoDescuento.PORCENTAJE, cotizacion.getDescuentoEspecialValor()) + ")";
        }
        return motivo;
    }
}
