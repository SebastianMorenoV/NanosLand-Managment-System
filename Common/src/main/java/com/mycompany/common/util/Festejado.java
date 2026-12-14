package com.mycompany.common.util;

/**
 * El festejado como se muestra en pantallas y documentos: el nombre con la edad, por ejemplo
 * "Sofía (5 años)". El nombre y la edad se guardan aparte, pero se ven como un solo dato.
 */
public final class Festejado {

    /** Edad más grande que se acepta (también hay fiestas de adultos). */
    public static final int EDAD_MAXIMA = 120;

    private Festejado() {
    }

    /** "5 años", "1 año" o "menos de 1 año" (un bebé, por ejemplo en un bautizo). Nulo sin edad. */
    public static String edad(Integer edad) {
        if (edad == null) return null;
        if (edad <= 0) return "menos de 1 año";
        return edad == 1 ? "1 año" : edad + " años";
    }

    /** "Sofía (5 años)", solo el nombre, solo la edad, o nulo si no hay ninguno. */
    public static String texto(String nombre, Integer edad) {
        String limpio = nombre == null || nombre.isBlank() ? null : nombre.trim();
        String años = edad(edad);
        if (limpio == null) return años;
        return años == null ? limpio : limpio + " (" + años + ")";
    }
}
