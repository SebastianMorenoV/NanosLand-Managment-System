package com.mycompany.common.dtos;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * La caja de un día: abierta (con los totales que lleva hasta ahora) o ya con su corte.
 * Solo cuenta las ventas de productos.
 */
@Data
@NoArgsConstructor
public class CorteCajaDTO {
    private Long id;
    private LocalDate fecha;
    private LocalDateTime apertura;
    /** Correo de quien abrió la caja. */
    private String usuarioApertura;
    private double fondoInicial;
    private LocalDateTime cierre;
    /** Correo de quien hizo el corte. */
    private String usuarioCierre;
    private double ventasEfectivo;
    private double ventasTarjeta;
    private double ventasTransferencia;
    private int numeroVentas;
    private int ventasCanceladas;
    private double efectivoEsperado;
    private Double efectivoContado;
    private Double diferencia;
    private String nota;
    /** Piezas e importe de cada producto vendido (sin las ventas canceladas). */
    private List<ProductoVendido> productos = new ArrayList<>();

    public boolean isAbierta() {
        return cierre == null;
    }

    /** Todo lo vendido, en cualquier forma de pago. */
    public double getTotalVendido() {
        return redondear(ventasEfectivo + ventasTarjeta + ventasTransferencia);
    }

    /** "Sobrante", "Faltante" o "Cuadra". Nulo si todavía no se hace el corte. */
    public String getResultado() {
        if (diferencia == null) return null;
        if (Math.abs(diferencia) < 0.005) return "Cuadra";
        return diferencia > 0 ? "Sobrante" : "Faltante";
    }

    private static double redondear(double monto) {
        return Math.round(monto * 100.0) / 100.0;
    }

    @Data
    @NoArgsConstructor
    public static class ProductoVendido {
        private String nombre;
        private int piezas;
        private double importe;

        public ProductoVendido(String nombre, int piezas, double importe) {
            this.nombre = nombre;
            this.piezas = piezas;
            this.importe = importe;
        }
    }
}
