/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.common.mapper;


import com.mycompany.common.dtos.CotizacionDTO;
import com.mycompany.common.dtos.MejoraServicioDTO;
import com.mycompany.common.dtos.PaqueteServicioDTO;
import com.mycompany.common.dtos.ServicioDTO;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.CotizacionMejora;
import com.mycompany.persistencia.dominio.CotizacionServicioIncluido;
import com.mycompany.persistencia.dominio.CotizacionDatosPaquete;
import com.mycompany.common.dtos.DatosServicioPaqueteDTO;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class CotizacionMapper {

    public static CotizacionDTO toDTO(Cotizacion cotizacion) {
        if (cotizacion == null) return null;
        CotizacionDTO dto = new CotizacionDTO();
        dto.setId(cotizacion.getId());
        dto.setFolio(cotizacion.getFolio());
        if (cotizacion.getUsuario() != null) {
            dto.setUsuarioId(cotizacion.getUsuario().getId());
        }
        if (cotizacion.getEvento() != null) {
            dto.setFecha(cotizacion.getEvento().getFecha());
            dto.setTurno(cotizacion.getEvento().getTurno());
            dto.setHoraInicio(cotizacion.getEvento().getHoraInicio());
            dto.setHoraFin(cotizacion.getEvento().getHoraFin());
            dto.setNombreFestejado(cotizacion.getEvento().getNombreFestejado());
            dto.setEdadFestejado(cotizacion.getEvento().getEdadFestejado());
            dto.setTematica(cotizacion.getEvento().getTematica());
        }
        if (cotizacion.getCliente() != null) {
            dto.setClienteId(cotizacion.getCliente().getId());
            dto.setNombreCliente(cotizacion.getCliente().getNombre());
        }
        dto.setTotal(cotizacion.getTotal());
        dto.setNotas(cotizacion.getNotas());
        dto.setEstado(cotizacion.getEstado());
        if (cotizacion.getPaquete() != null) {
            dto.setPaqueteId(cotizacion.getPaquete().getId());
            dto.setNombrePaquete(cotizacion.getPaquete().getNombre());
        }
        if (cotizacion.tieneCopiaDelPaquete()) {
            dto.setPaqueteDescripcion(cotizacion.getPaqueteDescripcion() != null ? cotizacion.getPaqueteDescripcion() : "");
        }
        if (cotizacion.getComida() != null) {
            dto.setComidaId(cotizacion.getComida().getId());
            dto.setComidaNombre(cotizacion.getComida().getNombre());
        }
        dto.setPersonas(cotizacion.getPersonas());
        dto.setPrecioPaquete(cotizacion.getPrecioPaquete());
        dto.setPrecioLista(cotizacion.getPrecioLista());
        dto.setDescuentoNombre(cotizacion.getDescuentoNombre());
        dto.setDescuentoMonto(cotizacion.getDescuentoMonto());
        dto.setDescuentoEspecialMotivo(cotizacion.getDescuentoEspecialMotivo());
        dto.setDescuentoEspecialTipo(cotizacion.getDescuentoEspecialTipo());
        dto.setDescuentoEspecialValor(cotizacion.getDescuentoEspecialValor());
        dto.setDescuentoEspecialMonto(cotizacion.getDescuentoEspecialMonto());
        if (cotizacion.getServiciosExtra() != null) {
            dto.setDetalles(cotizacion.getServiciosExtra().stream()
                .map(DetalleCotizacionMapper::toDTO)
                .collect(Collectors.toList()));
        }
        return dto;
    }

    /**
     * Como {@link #toDTO}, más lo que se necesita para editarla: los servicios que incluía el paquete
     * como se vendió y sus mejoras. Aparte porque son dos consultas más por cotización y la lista de
     * cotizaciones no los usa.
     */
    public static CotizacionDTO toDTOCompleto(Cotizacion cotizacion) {
        CotizacionDTO dto = toDTO(cotizacion);
        if (dto == null) return null;
        if (cotizacion.tieneCopiaDelPaquete() && cotizacion.getServiciosIncluidos() != null) {
            List<PaqueteServicioDTO> incluidos = new ArrayList<>();
            for (CotizacionServicioIncluido copia : cotizacion.getServiciosIncluidos()) {
                if (copia == null || copia.getServicio() == null) continue;
                ServicioDTO servicio = ServicioMapper.toDTO(copia.getServicio());
                // El nombre como se vendió, aunque el servicio se haya renombrado después.
                servicio.setNombre(copia.getNombre());
                incluidos.add(new PaqueteServicioDTO(null, servicio, copia.getCantidad(), 0));
            }
            dto.setServiciosIncluidos(incluidos);
        }
        List<MejoraServicioDTO> mejoras = new ArrayList<>();
        if (cotizacion.getMejoras() != null) {
            for (CotizacionMejora m : cotizacion.getMejoras()) {
                if (m == null) continue;
                MejoraServicioDTO mejora = new MejoraServicioDTO();
                mejora.setServicioOriginalId(m.getServicioOriginal() != null ? m.getServicioOriginal().getId() : null);
                mejora.setNombreOriginal(m.getNombreOriginal());
                mejora.setServicioMejoraId(m.getServicioMejora() != null ? m.getServicioMejora().getId() : null);
                mejora.setNombreMejora(m.getNombreMejora());
                mejora.setPrecio(m.getPrecio());
                mejoras.add(mejora);
            }
        }
        dto.setMejoras(mejoras);
        List<DatosServicioPaqueteDTO> datos = new ArrayList<>();
        if (cotizacion.getDatosPaquete() != null) {
            for (CotizacionDatosPaquete d : cotizacion.getDatosPaquete()) {
                if (d == null) continue;
                datos.add(new DatosServicioPaqueteDTO(d.getServicioId(), d.getHoraLlegada(), d.getEspecificaciones()));
            }
        }
        dto.setDatosPaquete(datos);
        return dto;
    }

    /** Solo datos simples: paquete, comida, personas, precio y relaciones los asignan los casos de uso. */
    public static Cotizacion toEntity(CotizacionDTO dto) {
        if (dto == null) return null;
        Cotizacion cotizacion = new Cotizacion();
        cotizacion.setId(dto.getId());
        cotizacion.setFolio(dto.getFolio());
        cotizacion.setTotal(dto.getTotal());
        cotizacion.setNotas(dto.getNotas());
        cotizacion.setEstado(dto.getEstado());
        return cotizacion;
    }
}