package com.mycompany.persistencia.dominio;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * La caja de las ventas de un día: se abre con el efectivo con el que empieza (fondo) y al
 * final se hace el corte, comparando el efectivo que debería haber con el que se contó.
 * Hay uno por día. Solo cuenta las ventas de productos, no los pagos de los eventos.
 *
 * Mientras está abierta, los totales no se guardan (se calculan de sus ventas); al hacer el
 * corte quedan fijos.
 */
@Entity
@Table(name = "cortes_caja")
@Getter
@Setter
@ToString
@NoArgsConstructor
public class CorteCaja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** El día de la caja; uno por día. */
    @Column(nullable = false, unique = true)
    private LocalDate fecha;

    @Column(nullable = false)
    private LocalDateTime apertura;

    /** Quién abrió la caja. Nulo si después se eliminó ese usuario. */
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_apertura_id")
    private Usuario usuarioApertura;

    /** Efectivo con el que empezó la caja. */
    @Column(name = "fondo_inicial", nullable = false)
    private double fondoInicial;

    /** Cuándo se hizo el corte; nulo mientras la caja está abierta. */
    private LocalDateTime cierre;

    /** Quién hizo el corte. Nulo si sigue abierta o si después se eliminó ese usuario. */
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_cierre_id")
    private Usuario usuarioCierre;

    @Column(name = "ventas_efectivo")
    private double ventasEfectivo;

    @Column(name = "ventas_tarjeta")
    private double ventasTarjeta;

    @Column(name = "ventas_transferencia")
    private double ventasTransferencia;

    /** Ventas que cuentan (no canceladas). */
    @Column(name = "numero_ventas")
    private int numeroVentas;

    @Column(name = "ventas_canceladas")
    private int ventasCanceladas;

    /** Fondo inicial más las ventas en efectivo. */
    @Column(name = "efectivo_esperado")
    private double efectivoEsperado;

    /** El efectivo que se contó en la caja al hacer el corte. */
    @Column(name = "efectivo_contado")
    private Double efectivoContado;

    /** Contado menos esperado: positivo si sobra, negativo si falta. */
    private Double diferencia;

    @Column(length = 255)
    private String nota;

    public boolean isAbierta() {
        return cierre == null;
    }
}
