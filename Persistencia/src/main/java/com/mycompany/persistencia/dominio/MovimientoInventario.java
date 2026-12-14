package com.mycompany.persistencia.dominio;

import com.mycompany.persistencia.enums.TipoMovimientoInventario;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import java.time.LocalDateTime;

/**
 * Un cambio en la existencia de un producto: surtido, venta, cancelación o conteo. Nunca se
 * borra: si un día no cuadra el inventario, aquí se ve por qué.
 */
@Entity
@Table(name = "movimientos_inventario")
@Getter
@Setter
@ToString
@NoArgsConstructor
public class MovimientoInventario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private TipoMovimientoInventario tipo;

    /** Piezas que entraron (positivo) o salieron (negativo). */
    @Column(nullable = false)
    private int cantidad;

    /** Cuántas quedaron después del movimiento. */
    @Column(name = "existencia_resultante", nullable = false)
    private int existenciaResultante;

    @Column(name = "fecha_hora", nullable = false)
    private LocalDateTime fechaHora;

    /** Quién lo hizo. Nulo si después se eliminó ese usuario: el movimiento se conserva. */
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    /** La venta que lo causó, si fue una venta o su cancelación. */
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venta_id")
    private Venta venta;

    @Column(length = 255)
    private String nota;
}
