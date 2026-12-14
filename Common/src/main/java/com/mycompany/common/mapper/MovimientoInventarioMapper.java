package com.mycompany.common.mapper;

import com.mycompany.common.dtos.MovimientoInventarioDTO;
import com.mycompany.persistencia.dominio.MovimientoInventario;

public final class MovimientoInventarioMapper {

    private MovimientoInventarioMapper() {
    }

    public static MovimientoInventarioDTO toDTO(MovimientoInventario movimiento) {
        if (movimiento == null) return null;
        MovimientoInventarioDTO dto = new MovimientoInventarioDTO();
        dto.setFechaHora(movimiento.getFechaHora());
        dto.setTipo(movimiento.getTipo());
        dto.setCantidad(movimiento.getCantidad());
        dto.setExistenciaResultante(movimiento.getExistenciaResultante());
        dto.setUsuario(movimiento.getUsuario() != null ? movimiento.getUsuario().getCorreo() : null);
        dto.setFolioVenta(movimiento.getVenta() != null ? movimiento.getVenta().getFolio() : null);
        dto.setNota(movimiento.getNota());
        return dto;
    }
}
