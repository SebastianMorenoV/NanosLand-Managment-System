package com.mycompany.presentacion.utils;

import com.mycompany.common.dtos.CorteCajaDTO;
import com.mycompany.common.dtos.ReporteLogisticaSemanalDTO;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import javafx.geometry.HPos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** El resumen de un corte de caja en pantalla: efectivo, ventas y productos vendidos. */
public final class ResumenCorteCaja {

    public static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy",
            new Locale("es", "MX"));

    private ResumenCorteCaja() {
    }

    public static Node de(CorteCajaDTO corte) {
        GridPane tabla = new GridPane();
        tabla.setHgap(24);
        tabla.setVgap(4);
        ColumnConstraints concepto = new ColumnConstraints();
        concepto.setHgrow(Priority.ALWAYS);
        ColumnConstraints monto = new ColumnConstraints();
        monto.setHalignment(HPos.RIGHT);
        tabla.getColumnConstraints().addAll(concepto, monto);

        int fila = 0;
        fila = seccion(tabla, fila, "EFECTIVO EN CAJA");
        fila = renglon(tabla, fila, "Fondo inicial", dinero(corte.getFondoInicial()), false);
        fila = renglon(tabla, fila, "+ Ventas en efectivo", dinero(corte.getVentasEfectivo()), false);
        fila = renglon(tabla, fila, "= Efectivo que debe haber", dinero(corte.getEfectivoEsperado()), true);
        if (!corte.isAbierta()) {
            fila = renglon(tabla, fila, "Efectivo contado", dinero(corte.getEfectivoContado()), true);
            Label lblConcepto = new Label("Diferencia (" + corte.getResultado().toLowerCase() + ")");
            Label lblMonto = new Label(dineroConSigno(corte.getDiferencia()));
            String estilo = "Faltante".equals(corte.getResultado()) ? "corte-faltante" : "corte-sobrante";
            lblConcepto.getStyleClass().add(estilo);
            lblMonto.getStyleClass().add(estilo);
            tabla.add(lblConcepto, 0, fila);
            tabla.add(lblMonto, 1, fila++);
        }

        fila = seccion(tabla, fila, "VENTAS");
        fila = renglon(tabla, fila, "Efectivo", dinero(corte.getVentasEfectivo()), false);
        fila = renglon(tabla, fila, "Tarjeta (no está en la caja)", dinero(corte.getVentasTarjeta()), false);
        fila = renglon(tabla, fila, "Transferencia (no está en la caja)", dinero(corte.getVentasTransferencia()), false);
        fila = renglon(tabla, fila, "Total vendido", dinero(corte.getTotalVendido()), true);
        fila = renglon(tabla, fila, "Ventas registradas · canceladas",
                corte.getNumeroVentas() + " · " + corte.getVentasCanceladas(), false);

        fila = seccion(tabla, fila, "PRODUCTOS VENDIDOS");
        if (corte.getProductos().isEmpty()) {
            Label ninguno = new Label("No se vendió ningún producto.");
            ninguno.getStyleClass().add("caja-detalle");
            tabla.add(ninguno, 0, fila++, 2, 1);
        }
        for (CorteCajaDTO.ProductoVendido vendido : corte.getProductos()) {
            fila = renglon(tabla, fila, vendido.getPiezas() + " × " + vendido.getNombre(),
                    dinero(vendido.getImporte()), false);
        }

        VBox contenido = new VBox(10, encabezado(corte), tabla);
        if (corte.getNota() != null) {
            Label nota = new Label("Nota: " + corte.getNota());
            nota.setWrapText(true);
            nota.getStyleClass().add("corte-concepto");
            contenido.getChildren().add(nota);
        }
        return contenido;
    }

    private static Node encabezado(CorteCajaDTO corte) {
        Label dia = new Label(capitalizar(corte.getFecha().format(DIA)));
        dia.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        String quien = "Abrió " + hora(corte.getApertura()) + " · " + nulo(corte.getUsuarioApertura());
        if (!corte.isAbierta()) {
            quien += "\nCorte " + hora(corte.getCierre()) + " · " + nulo(corte.getUsuarioCierre());
        }
        Label detalle = new Label(quien);
        detalle.getStyleClass().add("caja-detalle");
        return new VBox(2, dia, detalle);
    }

    private static int seccion(GridPane tabla, int fila, String texto) {
        Label titulo = new Label(texto);
        titulo.getStyleClass().add("corte-seccion");
        tabla.add(titulo, 0, fila, 2, 1);
        return fila + 1;
    }

    private static int renglon(GridPane tabla, int fila, String concepto, String monto, boolean total) {
        Label lblConcepto = new Label(concepto);
        lblConcepto.getStyleClass().add("corte-concepto");
        Label lblMonto = new Label(monto);
        lblMonto.getStyleClass().add("corte-monto");
        if (total) {
            lblConcepto.getStyleClass().add("corte-total");
            lblMonto.getStyleClass().add("corte-total");
        }
        tabla.add(lblConcepto, 0, fila);
        tabla.add(lblMonto, 1, fila);
        return fila + 1;
    }

    public static String hora(LocalDateTime fechaHora) {
        return fechaHora == null ? "—" : ReporteLogisticaSemanalDTO.horaTexto(fechaHora.toLocalTime());
    }

    public static String dinero(Double monto) {
        return monto == null ? "—" : String.format("$%,.2f", monto);
    }

    /** "+$20.00", "-$15.50" o "$0.00". */
    public static String dineroConSigno(Double monto) {
        if (monto == null) return "—";
        if (Math.abs(monto) < 0.005) return "$0.00";
        return (monto > 0 ? "+" : "-") + String.format("$%,.2f", Math.abs(monto));
    }

    private static String nulo(String texto) {
        return texto == null ? "—" : texto;
    }

    public static String capitalizar(String texto) {
        return texto.isEmpty() ? texto : Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
