package com.mycompany.persistencia.dominio;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * Artículo que el negocio vende aparte de los eventos (por ejemplo, calcetines
 * para los juegos). No tiene relación con servicios, paquetes ni cotizaciones.
 */
@Entity
@Table(name = "productos")
@Getter
@Setter
@ToString
@NoArgsConstructor
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private double precio;

    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean activo = true;

    /**
     * Cuántas piezas hay. Nulo mientras no se haya contado: un producto sin contar se puede
     * vender sin límite (así no se detienen las ventas de los productos que ya existían).
     * Cada cambio queda en {@link MovimientoInventario}.
     */
    @Column(name = "existencia")
    private Integer existencia;

    /** Con cuántas piezas o menos se avisa que quedan pocas. Nulo: sin aviso. */
    @Column(name = "existencia_minima")
    private Integer existenciaMinima;

    /** Si se lleva la cuenta de sus piezas (ya se contó al menos una vez). */
    public boolean controlaExistencia() {
        return existencia != null;
    }
}
