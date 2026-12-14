package com.mycompany.persistencia.enums;

import java.text.Normalizer;
import java.util.Locale;

/**
 * En qué parte del «Pedido de la semana» va un servicio: los grupos son los del cuaderno de la
 * encargada, en el mismo orden (lo que se le pide a cada proveedor). Lo que no se le pide a nadie
 * (horas extra, invitación digital...) va en {@link #NO_SE_PIDE} y no aparece en el pedido.
 */
public enum GrupoPedido {

    COMIDA("Comida"),
    AGUA("Agua"),
    BOLLITOS("Bollitos"),
    PAYASITAS("Payasitas"),
    PINTACARITAS("Pintacaritas"),
    MESERAS("Meseras"),
    DECORACION("Decoración"),
    REFRESCOS("Refrescos"),
    BARRA("Barra de snack"),
    PINATA("Piñata"),
    CAFE("Café"),
    CENTROS_MESA("Centros de mesa"),
    OTROS("Otros"),
    NO_SE_PIDE("No se pide");

    private final String etiqueta;

    GrupoPedido(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** Nombre para mostrar en pantalla. */
    public String getEtiqueta() {
        return etiqueta;
    }

    /** El grupo guardado, o el que se propone por su nombre si el servicio aún no tiene. */
    public static GrupoPedido de(GrupoPedido guardado, String nombre, CategoriaServicio categoria) {
        return guardado != null ? guardado : proponer(nombre, categoria);
    }

    /**
     * Grupo que corresponde a un servicio según su nombre (y si es comida). Lo que no se reconoce va
     * a {@link #OTROS}, para que aparezca en el pedido y se pueda cambiar en Servicios.
     */
    public static GrupoPedido proponer(String nombre, CategoriaServicio categoria) {
        if (categoria == CategoriaServicio.COMIDA) {
            return COMIDA;
        }
        String n = normalizar(nombre);
        if (n.isEmpty()) {
            return OTROS;
        }
        // Lo que no se encarga a ningún proveedor.
        if (n.contains("hora extra") || n.contains("invitacion") || n.contains("sobres")
                || n.contains("calcetin") || n.contains("canciones") || n.contains("neon libre")
                || n.startsWith("vela")) {
            return NO_SE_PIDE;
        }
        if (n.contains("centro de mesa") || n.contains("centros de mesa")) return CENTROS_MESA;
        // La de neón es la pintacaritas (aunque se llame payasita); la payasita «con pintacaritas» es payasita.
        if (n.contains("pintacaritas neon")) return PINTACARITAS;
        if (n.contains("payasit")) return PAYASITAS;
        if (n.contains("pintacaritas")) return PINTACARITAS;
        if (n.contains("bollito")) return BOLLITOS;
        if (n.contains("meser")) return MESERAS;
        if (n.contains("decoracion") || n.contains("mampara") || n.contains("globos")
                || n.contains("alfombra") || n.contains("coroplast")) return DECORACION;
        if (n.contains("refresco")) return REFRESCOS;
        if (n.contains("barra") || n.contains("charola") || n.contains("chamoy")) return BARRA;
        if (n.contains("pinata")) return PINATA;
        if (n.contains("cafe")) return CAFE;
        if (n.contains("agua")) return AGUA;
        if (n.contains("hot dog") || n.contains("hamburguesa") || n.contains("taquiza") || n.contains("tacos")
                || n.contains("pizza") || n.contains("barbacoa") || n.contains("tortita") || n.contains("snack")) {
            return COMIDA;
        }
        return OTROS;
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinAcentos.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
