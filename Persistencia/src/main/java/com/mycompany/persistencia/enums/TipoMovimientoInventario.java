package com.mycompany.persistencia.enums;

/** Por qué cambió la existencia de un producto. */
public enum TipoMovimientoInventario {
    /** Llegó mercancía. */
    SURTIDO("Surtido"),
    /** Se vendió. */
    VENTA("Venta"),
    /** Se canceló una venta y las piezas regresaron. */
    CANCELACION("Venta cancelada"),
    /** Se contaron las piezas y se capturó cuántas hay de verdad. */
    CONTEO("Conteo");

    private final String etiqueta;

    TipoMovimientoInventario(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
