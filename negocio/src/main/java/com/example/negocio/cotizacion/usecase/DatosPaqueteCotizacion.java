package com.example.negocio.cotizacion.usecase;

import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.DatosServicioPaqueteDTO;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.CotizacionDatosPaquete;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Hora de llegada y especificaciones de lo que incluye el paquete de una cotización (y de su
 * comida), como las de los extras. Van por el servicio que incluye el paquete: una mejora toma los
 * del servicio que reemplaza.
 */
public final class DatosPaqueteCotizacion {

    public static final int MAX_ESPECIFICACIONES = 500;

    /** Hora y especificaciones de un servicio del paquete; vacío si no se capturaron. */
    public record Datos(LocalTime hora, String especificaciones) {
        public static final Datos VACIO = new Datos(null, null);

        public boolean vacio() {
            return hora == null && especificaciones == null;
        }
    }

    private DatosPaqueteCotizacion() {
    }

    /**
     * Guarda en la cotización los datos capturados. Debe llamarse ya con el paquete, su copia y la
     * comida asignados: solo se conservan los de servicios que hoy incluye el paquete o de su comida.
     *
     * @param capturados null conserva los que tenía (también revisados contra el paquete).
     */
    public static void guardar(Cotizacion cotizacion, List<DatosServicioPaqueteDTO> capturados) {
        List<DatosServicioPaqueteDTO> datos = capturados != null ? capturados : comoSeCapturaron(cotizacion);
        Set<Long> validos = serviciosDelPaquete(cotizacion);
        Map<Long, CotizacionDatosPaquete> porServicio = new LinkedHashMap<>();
        for (DatosServicioPaqueteDTO dto : datos) {
            if (dto == null || dto.getServicioId() == null || !validos.contains(dto.getServicioId())) continue;
            String especificaciones = texto(dto.getEspecificaciones());
            if (especificaciones != null && especificaciones.length() > MAX_ESPECIFICACIONES) {
                throw new CotizacionException("Las especificaciones de un servicio del paquete no pueden pasar de "
                    + MAX_ESPECIFICACIONES + " caracteres.");
            }
            if (dto.getHoraLlegada() == null && especificaciones == null) {
                porServicio.remove(dto.getServicioId());
                continue;
            }
            CotizacionDatosPaquete fila = new CotizacionDatosPaquete();
            fila.setCotizacion(cotizacion);
            fila.setServicioId(dto.getServicioId());
            fila.setHoraLlegada(dto.getHoraLlegada());
            fila.setEspecificaciones(especificaciones);
            porServicio.put(dto.getServicioId(), fila);
        }
        // Se limpia la colección existente en lugar de reemplazarla (orphanRemoval).
        if (cotizacion.getDatosPaquete() == null) {
            cotizacion.setDatosPaquete(new ArrayList<>());
        }
        cotizacion.getDatosPaquete().clear();
        cotizacion.getDatosPaquete().addAll(porServicio.values());
    }

    /** Los datos capturados para un servicio del paquete (sin la mejora) o para la comida. */
    public static Datos de(Cotizacion cotizacion, Long servicioId) {
        if (cotizacion == null || servicioId == null || cotizacion.getDatosPaquete() == null) {
            return Datos.VACIO;
        }
        for (CotizacionDatosPaquete d : cotizacion.getDatosPaquete()) {
            if (d != null && servicioId.equals(d.getServicioId())) {
                return new Datos(d.getHoraLlegada(), texto(d.getEspecificaciones()));
            }
        }
        return Datos.VACIO;
    }

    private static List<DatosServicioPaqueteDTO> comoSeCapturaron(Cotizacion cotizacion) {
        List<DatosServicioPaqueteDTO> datos = new ArrayList<>();
        if (cotizacion.getDatosPaquete() != null) {
            for (CotizacionDatosPaquete d : cotizacion.getDatosPaquete()) {
                if (d == null) continue;
                datos.add(new DatosServicioPaqueteDTO(d.getServicioId(), d.getHoraLlegada(), d.getEspecificaciones()));
            }
        }
        return datos;
    }

    /** Servicios que incluye el paquete vendido (sin mejoras) y la comida elegida. */
    private static Set<Long> serviciosDelPaquete(Cotizacion cotizacion) {
        Set<Long> ids = new HashSet<>();
        for (PaqueteCotizado.Incluido incluido : PaqueteCotizado.serviciosIncluidos(cotizacion)) {
            if (incluido.servicio() != null && incluido.servicio().getId() != null) {
                ids.add(incluido.servicio().getId());
            }
        }
        if (cotizacion.getComida() != null && cotizacion.getComida().getId() != null) {
            ids.add(cotizacion.getComida().getId());
        }
        return ids;
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
