package com.mycompany.common.mapper;

import com.mycompany.common.dtos.AnotacionBitacoraDTO;
import com.mycompany.persistencia.dominio.AnotacionBitacora;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.enums.EstadoCotizacion;
import java.util.List;

public final class AnotacionBitacoraMapper {

    private AnotacionBitacoraMapper() {
    }

    public static AnotacionBitacoraDTO toDTO(AnotacionBitacora entity) {
        if (entity == null) {
            return null;
        }
        AnotacionBitacoraDTO dto = new AnotacionBitacoraDTO();
        dto.setId(entity.getId());
        dto.setTexto(entity.getTexto());
        dto.setEtiqueta(entity.getEtiqueta());
        dto.setFechaHora(entity.getFechaHora());
        dto.setFechaEdicion(entity.getFechaEdicion());
        if (entity.getAutor() != null) {
            dto.setAutorId(entity.getAutor().getId());
            dto.setAutorNombre(nombreCorto(entity.getAutor().getCorreo()));
        }

        Cotizacion cotizacion = entity.getCotizacion();
        if (cotizacion != null) {
            dto.setCotizacionId(cotizacion.getId());
            dto.setFolio(cotizacion.getFolio());
            dto.setCotizacionEliminada(cotizacion.getEstado() == EstadoCotizacion.ELIMINADA);
            if (cotizacion.getCliente() != null) {
                dto.setClienteId(cotizacion.getCliente().getId());
                dto.setClienteNombre(cotizacion.getCliente().getNombre());
            }
            Evento evento = cotizacion.getEvento();
            if (evento != null) {
                dto.setNombreFestejado(evento.getNombreFestejado());
                dto.setFechaEvento(evento.getFecha());
                dto.setEstadoEvento(evento.getEstado());
            }
        }
        return dto;
    }

    public static List<AnotacionBitacoraDTO> toDTOList(List<AnotacionBitacora> entities) {
        return entities == null ? List.of() : entities.stream().map(AnotacionBitacoraMapper::toDTO).toList();
    }

    /** "lluvia@nanosland.com" → "lluvia": los usuarios del sistema no tienen otro nombre. */
    static String nombreCorto(String correo) {
        if (correo == null || correo.isBlank()) {
            return null;
        }
        int arroba = correo.indexOf('@');
        return arroba > 0 ? correo.substring(0, arroba) : correo;
    }
}
