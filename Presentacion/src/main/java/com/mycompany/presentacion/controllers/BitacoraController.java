package com.mycompany.presentacion.controllers;

import com.example.negocio.bitacora.usecase.BitacoraEventosUseCase;
import com.mycompany.common.dtos.AnotacionBitacoraDTO;
import com.mycompany.persistencia.enums.EtiquetaBitacora;
import com.mycompany.presentacion.utils.DialogoBitacora;
import java.util.List;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;

/**
 * Pantalla Bitácora: todas las anotaciones privadas de los eventos, agrupadas por
 * evento (el de la anotación más reciente primero), con búsqueda y filtro por etiqueta.
 */
@Controller
@RequiredArgsConstructor
public class BitacoraController {

    private final BitacoraEventosUseCase bitacoraEventosUseCase;

    @FXML private HBox boxFiltros;
    @FXML private TextField txtBuscar;
    @FXML private Label lblResumen;
    @FXML private VBox listaBitacora;

    /** Se crea en cada carga de la vista: el controlador es uno solo y se reutiliza. */
    private ToggleGroup grupoFiltro;
    private final PauseTransition esperaBusqueda = new PauseTransition(Duration.millis(250));

    @FXML
    public void initialize() {
        grupoFiltro = new ToggleGroup();
        ToggleButton todas = filtro("Todas", null);
        boxFiltros.getChildren().add(0, todas);
        int i = 1;
        for (EtiquetaBitacora etiqueta : EtiquetaBitacora.values()) {
            boxFiltros.getChildren().add(i++, filtro(etiqueta.getTexto(), etiqueta));
        }
        todas.setSelected(true);
        // Siempre queda un filtro elegido.
        grupoFiltro.selectedToggleProperty().addListener((obs, antes, ahora) -> {
            if (ahora == null) {
                antes.setSelected(true);
            } else {
                cargar();
            }
        });

        esperaBusqueda.setOnFinished(e -> cargar());
        txtBuscar.textProperty().addListener((obs, a, b) -> esperaBusqueda.playFromStart());
        cargar();
    }

    private ToggleButton filtro(String texto, EtiquetaBitacora etiqueta) {
        ToggleButton boton = new ToggleButton(texto);
        boton.setUserData(etiqueta);
        boton.setToggleGroup(grupoFiltro);
        boton.getStyleClass().add("pestana");
        boton.setMinWidth(Region.USE_PREF_SIZE);
        return boton;
    }

    private void cargar() {
        EtiquetaBitacora etiqueta = grupoFiltro.getSelectedToggle() != null
                ? (EtiquetaBitacora) grupoFiltro.getSelectedToggle().getUserData() : null;
        String texto = txtBuscar.getText();
        boolean filtrando = etiqueta != null || (texto != null && !texto.isBlank());

        listaBitacora.getChildren().clear();
        List<AnotacionBitacoraDTO> anotaciones;
        try {
            anotaciones = bitacoraEventosUseCase.buscar(texto, etiqueta);
        } catch (Exception ex) {
            lblResumen.setText("");
            listaBitacora.getChildren().add(vacia("No se pudo cargar la bitácora: " + ex.getMessage()));
            return;
        }

        List<List<AnotacionBitacoraDTO>> grupos = DialogoBitacora.agruparPorEvento(anotaciones);
        int n = anotaciones.size();
        int eventos = grupos.size();
        lblResumen.setText(n == 0 ? "" : n + (n == 1 ? " ANOTACIÓN" : " ANOTACIONES")
                + " DE " + eventos + (eventos == 1 ? " EVENTO" : " EVENTOS"));

        if (grupos.isEmpty()) {
            listaBitacora.getChildren().add(vacia(filtrando
                    ? "No hay anotaciones que coincidan con la búsqueda."
                    : "Todavía no hay anotaciones. Se escriben desde el detalle de cada evento o desde su cotización."));
            return;
        }
        for (List<AnotacionBitacoraDTO> grupo : grupos) {
            AnotacionBitacoraDTO primera = grupo.get(0);
            Button abrir = new Button("Abrir");
            abrir.getStyleClass().add("boton-azul-claro");
            abrir.setMinWidth(Region.USE_PREF_SIZE);
            abrir.setOnAction(e -> {
                DialogoBitacora.abrirDeEvento(listaBitacora.getScene().getWindow(), primera.getCotizacionId(),
                        primera.getEventoTexto() + " · " + primera.getClienteNombre());
                cargar();
            });
            listaBitacora.getChildren().add(DialogoBitacora.grupoEvento(grupo, abrir));
        }
    }

    private static Label vacia(String texto) {
        Label lbl = new Label(texto);
        lbl.getStyleClass().add("lista-vacia");
        lbl.setWrapText(true);
        return lbl;
    }
}
