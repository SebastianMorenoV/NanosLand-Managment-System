package com.example.negocio.estadoCuenta.usecase;

/**
 * Cuánto debe un evento. Es la única fórmula del saldo: la usan el desglose del
 * estado de cuenta y el calendario de cobranza, para que nunca den números distintos.
 *
 * @param granTotal total pactado en la cotización más los cargos extra del evento
 * @param pagado    suma de los pagos de la cotización
 */
public record SaldoEvento(double granTotal, double pagado) {

    /** Diferencias menores a medio centavo se toman como saldo cero (redondeos). */
    private static final double TOLERANCIA = 0.005;

    public static SaldoEvento de(double totalCotizacion, double cargosExtra, double pagado) {
        return new SaldoEvento(totalCotizacion + cargosExtra, pagado);
    }

    public double pendiente() {
        return granTotal - pagado;
    }

    public boolean liquidado() {
        return pendiente() < TOLERANCIA;
    }
}
