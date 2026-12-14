package com.mycompany.presentacion.controllers;

import com.example.negocio.logistica.usecase.GenerarReporteLogisticaSemanalUseCase;
import com.example.negocio.reporte.usecase.ExportarReporteUseCase;
import com.mycompany.common.dtos.ReporteLogisticaSemanalDTO;
import com.mycompany.presentacion.config.RegistroErrores;
import com.mycompany.presentacion.utils.Espera;
import java.io.File;
import java.io.InputStream;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;

/**
 * Ventana del «Pedido de la semana»: lo que hay que pedir por grupo (comida, bollitos, payasitas...)
 * y día por día, como en el cuaderno de la encargada.
 */
@Controller
@RequiredArgsConstructor
public class ReporteLogisticaSemanalController {

    private final GenerarReporteLogisticaSemanalUseCase generarReporteUseCase;
    private final ExportarReporteUseCase exportarReporteUseCase;

    @FXML private Label lblSemana;
    @FXML private VBox contenido;
    @FXML private Button btnExportar;
    @FXML private Button btnEstaSemana;

    /** Cualquier día de la semana mostrada. */
    private LocalDate fechaSemana;
    private ReporteLogisticaSemanalDTO reporte;

    @FXML
    public void initialize() {
        // El controlador se reutiliza entre aperturas: siempre empieza en la semana actual.
        mostrarSemana(LocalDate.now());
    }

    @FXML
    private void semanaAnterior() {
        mostrarSemana(fechaSemana.minusWeeks(1));
    }

    @FXML
    private void semanaSiguiente() {
        mostrarSemana(fechaSemana.plusWeeks(1));
    }

    @FXML
    private void semanaActual() {
        mostrarSemana(LocalDate.now());
    }

    private void mostrarSemana(LocalDate fecha) {
        try {
            ReporteLogisticaSemanalDTO nuevo = generarReporteUseCase.generar(fecha);
            fechaSemana = fecha;
            reporte = nuevo;
        } catch (Exception e) {
            e.printStackTrace();
            RegistroErrores.avisar("No se pudo cargar el pedido de la semana", e);
            return;
        }
        lblSemana.setText(reporte.getRango());

        // "Volver a esta semana" solo aparece cuando se está viendo otra.
        boolean esEstaSemana = reporte.getInicio()
                .equals(LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
        btnEstaSemana.setVisible(!esEstaSemana);
        btnEstaSemana.setManaged(!esEstaSemana);

        contenido.getChildren().clear();
        if (reporte.getGrupos().isEmpty()) {
            Label vacio = new Label("No hay nada que pedir esta semana: no hay eventos confirmados.");
            vacio.getStyleClass().add("pedido-vacio");
            vacio.setWrapText(true);
            contenido.getChildren().add(vacio);
            return;
        }
        for (ReporteLogisticaSemanalDTO.GrupoSemana grupo : reporte.getGrupos()) {
            contenido.getChildren().add(tarjetaGrupo(grupo));
        }
    }

    /**
     * Un grupo del pedido como la hoja del cuaderno: su encabezado lleva la semana, para que una
     * captura de solo esta parte se entienda sola, y abajo los siete días con lo que se pide.
     */
    private VBox tarjetaGrupo(ReporteLogisticaSemanalDTO.GrupoSemana grupo) {
        Label lblGrupo = new Label(grupo.getNombre());
        lblGrupo.getStyleClass().add("pedido-grupo-nombre");
        lblGrupo.setMinWidth(Region.USE_PREF_SIZE);
        Label lblSemana = new Label(reporte.getTitulo());
        lblSemana.getStyleClass().add("pedido-grupo-semana");
        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        HBox encabezado = new HBox(12, lblGrupo, espacio, lblSemana);
        encabezado.setAlignment(Pos.CENTER_LEFT);
        encabezado.getStyleClass().add("pedido-grupo-encabezado");

        VBox tarjeta = new VBox(encabezado);
        tarjeta.getStyleClass().add("pedido-grupo");
        LocalDate hoy = LocalDate.now();
        for (ReporteLogisticaSemanalDTO.DiaPedido dia : grupo.getDias()) {
            Label lblDia = new Label(dia.getEtiqueta());
            lblDia.getStyleClass().add("pedido-dia");
            if (dia.getFecha().equals(hoy)) lblDia.getStyleClass().add("pedido-dia-hoy");
            lblDia.setMinWidth(64);
            lblDia.setPrefWidth(64);

            VBox entradas = new VBox(3);
            HBox.setHgrow(entradas, Priority.ALWAYS);
            if (dia.getEntradas().isEmpty()) {
                Label nada = new Label("—");
                nada.getStyleClass().add("pedido-nada");
                entradas.getChildren().add(nada);
            }
            for (ReporteLogisticaSemanalDTO.EntradaPedido entrada : dia.getEntradas()) {
                entradas.getChildren().add(filaEntrada(entrada));
            }
            HBox fila = new HBox(10, lblDia, entradas);
            fila.setAlignment(Pos.TOP_LEFT);
            fila.getStyleClass().add("pedido-fila");
            tarjeta.getChildren().add(fila);
        }
        return tarjeta;
    }

    private HBox filaEntrada(ReporteLogisticaSemanalDTO.EntradaPedido entrada) {
        Label hora = new Label(entrada.getHoraTexto());
        hora.getStyleClass().add(entrada.isSinHora() ? "pedido-sin-hora" : "pedido-hora");
        hora.setMinWidth(70);
        Label texto = new Label(entrada.getTexto() + (entrada.isExtra() ? "  (extra)" : ""));
        texto.getStyleClass().add("pedido-texto");
        texto.setWrapText(true);
        HBox.setHgrow(texto, Priority.ALWAYS);
        HBox fila = new HBox(6, hora, texto);
        fila.setAlignment(Pos.TOP_LEFT);
        if (entrada.getEvento() != null) {
            javafx.scene.control.Tooltip.install(fila, new javafx.scene.control.Tooltip(entrada.getEvento()));
        }
        return fila;
    }

    @FXML
    private void exportarPDF() {
        if (reporte == null) {
            return;
        }
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Guardar el pedido de la semana");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Archivos PDF (*.pdf)", "*.pdf"));
        fileChooser.setInitialFileName("Pedido_semana_" + reporte.getInicio() + ".pdf");
        com.mycompany.presentacion.utils.DialogoGuardarPdf.abrirEnDocumentos(fileChooser);

        File archivo = fileChooser.showSaveDialog(btnExportar.getScene().getWindow());
        if (archivo == null) {
            return;
        }
        ReporteLogisticaSemanalDTO datos = reporte;
        Espera.ejecutar(btnExportar, "Generando el PDF…", () -> {
            try (InputStream logoStream = getClass().getResourceAsStream("/Logo Nanos.png")) {
                exportarReporteUseCase.exportarLogisticaSemanalPDF(datos, logoStream, archivo.getAbsolutePath());
            }
            // Se abre de una vez, listo para ver o imprimir.
            try {
                java.awt.Desktop.getDesktop().open(archivo);
                return true;
            } catch (Exception e) {
                e.printStackTrace();
                return false;
            }
        }, abierto -> {
            if (!abierto) {
                mostrarAviso(Alert.AlertType.INFORMATION, "El PDF se guardó en:\n" + archivo.getAbsolutePath());
            }
        }, error -> mostrarAviso(Alert.AlertType.ERROR,
                "No se pudo guardar el PDF. Si ese archivo está abierto, ciérralo e intenta de nuevo."));
    }

    private void mostrarAviso(Alert.AlertType tipo, String mensaje) {
        Alert alert = new Alert(tipo);
        alert.setTitle("Pedido de la semana");
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }

    @FXML
    private void cerrar() {
        ((Stage) contenido.getScene().getWindow()).close();
    }
}
