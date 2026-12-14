package com.mycompany.common.dtos;

import com.mycompany.persistencia.enums.TipoMovimientoInventario;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Un cambio en la existencia de un producto, para su historial. */
@Data
@NoArgsConstructor
public class MovimientoInventarioDTO {
    private LocalDateTime fechaHora;
    private TipoMovimientoInventario tipo;
    /** Piezas que entraron (positivo) o salieron (negativo). */
    private int cantidad;
    private int existenciaResultante;
    /** Correo de quien lo hizo; nulo si se eliminó el usuario. */
    private String usuario;
    /** Folio de la venta que lo causó, si fue una venta o su cancelación. */
    private String folioVenta;
    private String nota;

    /** "+20" o "-3". */
    public String getCantidadTexto() {
        return (cantidad > 0 ? "+" : "") + cantidad;
    }

    /** Qué pasó: "Venta VEN-2026-0012", "Surtido · llegó el pedido", ... */
    public String getDescripcion() {
        StringBuilder texto = new StringBuilder(tipo != null ? tipo.getEtiqueta() : "");
        if (folioVenta != null) texto.append(' ').append(folioVenta);
        if (nota != null && !nota.isBlank()) texto.append(" · ").append(nota.trim());
        return texto.toString();
    }
}
