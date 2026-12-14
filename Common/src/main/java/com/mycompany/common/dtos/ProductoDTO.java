package com.mycompany.common.dtos;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ProductoDTO {
    private Long id;
    private String nombre;
    private double precio;
    /** Cuántas piezas hay; nulo si todavía no se cuenta (se vende sin límite). */
    private Integer existencia;
    /** Con cuántas o menos se avisa que quedan pocas; nulo sin aviso. */
    private Integer existenciaMinima;

    /** Todavía no se cuentan sus piezas. */
    public boolean isSinContar() {
        return existencia == null;
    }

    public boolean isAgotado() {
        return existencia != null && existencia <= 0;
    }

    /** Quedan pocas: en el mínimo o abajo, sin estar agotado. */
    public boolean isQuedanPocos() {
        return existencia != null && existencia > 0
            && existenciaMinima != null && existencia <= existenciaMinima;
    }

    /** "Quedan 12", "Agotado" o "Sin contar". */
    public String getTextoExistencia() {
        if (existencia == null) return "Sin contar";
        if (existencia <= 0) return "Agotado";
        return "Quedan " + existencia;
    }
}
