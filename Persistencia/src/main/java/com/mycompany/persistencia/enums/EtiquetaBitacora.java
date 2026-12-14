package com.mycompany.persistencia.enums;

/** Tema de una anotación de la bitácora de eventos, para encontrarla después. */
public enum EtiquetaBitacora {
    ANFITRIONES("Anfitriones"),
    PROVEEDORES("Proveedores"),
    INCIDENTES("Incidentes"),
    OTRO("Otro");

    private final String texto;

    EtiquetaBitacora(String texto) {
        this.texto = texto;
    }

    public String getTexto() {
        return texto;
    }

    @Override
    public String toString() {
        return texto;
    }
}
