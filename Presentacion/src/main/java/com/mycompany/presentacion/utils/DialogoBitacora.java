package com.mycompany.presentacion.utils;

import com.example.negocio.bitacora.usecase.BitacoraEventosUseCase;
import com.mycompany.common.dtos.AnotacionBitacoraDTO;
import com.mycompany.persistencia.enums.EtiquetaBitacora;
import com.mycompany.presentacion.context.SesionContext;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * Ventanas de la bitácora de eventos: anotaciones privadas que solo se ven en el
 * sistema (nunca salen en el contrato ni en otro documento).
 */
public final class DialogoBitacora {

    private DialogoBitacora() {
    }

    /**
     * Bitácora de un evento: leer, agregar, corregir y borrar anotaciones.
     *
     * @param descripcionEvento qué evento es, por ejemplo "Fiesta de Lucía · 14 mar 2026 · Patricia Soto"
     */
    public static void abrirDeEvento(Window propietario, Long cotizacionId, String descripcionEvento) {
        if (cotizacionId == null) {
            return;
        }
        new VentanaEvento(propietario, cotizacionId, descripcionEvento).mostrar();
    }

    /** Lo que se anotó de los otros eventos de un cliente, solo para leer. */
    public static void abrirDelCliente(Window propietario, String clienteNombre, List<AnotacionBitacoraDTO> anotaciones) {
        Dialog<Void> dialogo = new Dialog<>();
        dialogo.setTitle("Bitácora del cliente");
        dialogo.getDialogPane().getButtonTypes().add(new ButtonType("Cerrar", ButtonBar.ButtonData.CANCEL_CLOSE));

        VBox lista = new VBox(14);
        for (List<AnotacionBitacoraDTO> grupo : agruparPorEvento(anotaciones)) {
            lista.getChildren().add(grupoEvento(grupo, null));
        }
        VBox contenido = new VBox(16,
                ModalHelper.encabezado("Lo que se anotó de " + clienteNombre,
                        "Anotaciones de la bitácora de sus otros eventos. Son privadas: no salen en ningún documento."),
                desplazable(lista, 440));
        contenido.setPrefWidth(660);
        dialogo.getDialogPane().setContent(contenido);
        ModalHelper.aplicarEstilo(dialogo, propietario);
        dialogo.showAndWait();
    }

    /** Agrupa las anotaciones por evento, conservando el orden (el evento con la anotación más reciente primero). */
    public static List<List<AnotacionBitacoraDTO>> agruparPorEvento(List<AnotacionBitacoraDTO> anotaciones) {
        Map<Long, List<AnotacionBitacoraDTO>> grupos = new LinkedHashMap<>();
        for (AnotacionBitacoraDTO a : anotaciones) {
            grupos.computeIfAbsent(a.getCotizacionId(), k -> new ArrayList<>()).add(a);
        }
        return new ArrayList<>(grupos.values());
    }

    /**
     * Un evento con sus anotaciones: encabezado (festejado, fecha, cliente y folio) y
     * debajo cada anotación.
     *
     * @param accion botón a la derecha del encabezado, o nulo
     */
    public static VBox grupoEvento(List<AnotacionBitacoraDTO> grupo, Node accion) {
        AnotacionBitacoraDTO primera = grupo.get(0);
        Label lblEvento = new Label(primera.getEventoTexto());
        lblEvento.getStyleClass().add("bitacora-grupo-titulo");
        lblEvento.setWrapText(true);
        int n = grupo.size();
        Label lblDatos = new Label(textoONada(primera.getClienteNombre()) + "  ·  " + textoONada(primera.getFolio())
                + "  ·  " + n + (n == 1 ? " anotación" : " anotaciones"));
        lblDatos.getStyleClass().add("bitacora-grupo-datos");

        VBox titulos = new VBox(2, lblEvento, lblDatos);
        HBox.setHgrow(titulos, Priority.ALWAYS);
        HBox encabezado = new HBox(10, titulos);
        if (accion != null) {
            encabezado.getChildren().add(accion);
        }

        VBox caja = new VBox(10, encabezado);
        caja.getStyleClass().add("bitacora-grupo");
        for (AnotacionBitacoraDTO a : grupo) {
            caja.getChildren().add(tarjeta(a, null, null));
        }
        return caja;
    }

    /**
     * Una anotación: etiqueta, quién y cuándo, y el texto. Con {@code alEditar} y
     * {@code alBorrar} muestra esos botones.
     */
    public static VBox tarjeta(AnotacionBitacoraDTO a, Runnable alEditar, Runnable alBorrar) {
        HBox linea = new HBox(8);
        linea.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        if (a.getEtiqueta() != null) {
            linea.getChildren().add(etiqueta(a.getEtiqueta()));
        }
        String cuando = a.getAutorTexto() + "  ·  " + a.getFechaHoraTexto()
                + (a.getFechaEdicion() != null ? "  ·  editada" : "");
        Label lblCuando = new Label(cuando);
        lblCuando.getStyleClass().add("bitacora-meta");
        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        linea.getChildren().addAll(lblCuando, espacio);
        if (alEditar != null) {
            linea.getChildren().add(botonChico("Editar", "boton-texto-gris", alEditar));
        }
        if (alBorrar != null) {
            linea.getChildren().add(botonChico("Borrar", "boton-texto-rojo", alBorrar));
        }

        Label lblTexto = new Label(a.getTexto());
        lblTexto.setWrapText(true);
        lblTexto.setMinHeight(Region.USE_PREF_SIZE);
        lblTexto.getStyleClass().add("bitacora-texto");

        VBox tarjeta = new VBox(6, linea, lblTexto);
        tarjeta.getStyleClass().add("bitacora-anotacion");
        return tarjeta;
    }

    public static Label etiqueta(EtiquetaBitacora etiqueta) {
        Label lbl = new Label(etiqueta.getTexto());
        lbl.getStyleClass().addAll("bitacora-etiqueta", "bitacora-etiqueta-" + etiqueta.name().toLowerCase());
        lbl.setMinWidth(Region.USE_PREF_SIZE);
        return lbl;
    }

    private static Button botonChico(String texto, String estilo, Runnable accion) {
        Button boton = new Button(texto);
        boton.getStyleClass().addAll(estilo, "bitacora-boton");
        boton.setMinWidth(Region.USE_PREF_SIZE);
        boton.setOnAction(e -> accion.run());
        return boton;
    }

    private static ScrollPane desplazable(VBox contenido, double alto) {
        contenido.getStyleClass().add("fondo-blanco");
        ScrollPane scroll = new ScrollPane(contenido);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportHeight(alto);
        scroll.getStyleClass().add("bitacora-scroll");
        return scroll;
    }

    private static String textoONada(String texto) {
        return texto != null ? texto : "";
    }

    /** Ventana de la bitácora de un evento. */
    private static final class VentanaEvento {

        private final Window propietario;
        private final Long cotizacionId;
        private final String descripcionEvento;
        private final BitacoraEventosUseCase bitacora;
        private final SesionContext sesion;

        private final Dialog<Void> dialogo = new Dialog<>();
        private final VBox lista = new VBox(10);
        private final Label lblTituloForm = new Label();
        private final Label lblCuantas = new Label();
        private final ToggleGroup grupoEtiquetas = new ToggleGroup();
        private final TextArea txtTexto = new TextArea();
        private final Label lblError = new Label();
        private final Button btnGuardar = new Button();
        private final Button btnCancelarEdicion = new Button("Cancelar");

        /** Anotación que se está corrigiendo; nula si se escribe una nueva. */
        private AnotacionBitacoraDTO editando;

        VentanaEvento(Window propietario, Long cotizacionId, String descripcionEvento) {
            this.propietario = propietario;
            this.cotizacionId = cotizacionId;
            this.descripcionEvento = descripcionEvento;
            var contexto = ViewSwitcher.getSpringContext();
            this.bitacora = contexto.getBean(BitacoraEventosUseCase.class);
            this.sesion = contexto.getBean(SesionContext.class);
        }

        void mostrar() {
            dialogo.setTitle("Bitácora del evento");
            dialogo.getDialogPane().getButtonTypes().add(new ButtonType("Cerrar", ButtonBar.ButtonData.CANCEL_CLOSE));

            VBox contenido = new VBox(16,
                    ModalHelper.encabezado("Bitácora del evento",
                            (descripcionEvento != null ? descripcionEvento + "\n" : "")
                            + "Solo se ve aquí en el sistema: no sale en el contrato ni en ningún documento."),
                    formulario(),
                    lblCuantas,
                    desplazable(lista, 300));
            lblCuantas.getStyleClass().add("label-pequeno");
            contenido.setPrefWidth(660);
            dialogo.getDialogPane().setContent(contenido);
            ModalHelper.aplicarEstilo(dialogo, propietario);

            // No perder sin querer lo que se escribió.
            dialogo.setOnCloseRequest(e -> {
                if (!txtTexto.getText().isBlank() && !confirmar("Tienes una anotación sin guardar",
                        "¿Cerrar la bitácora sin guardarla?", "Cerrar sin guardar")) {
                    e.consume();
                }
            });

            limpiarFormulario();
            recargar();
            dialogo.setOnShown(e -> txtTexto.requestFocus());
            dialogo.showAndWait();
        }

        private VBox formulario() {
            lblTituloForm.getStyleClass().add("label-pequeno");

            HBox chips = new HBox(6);
            chips.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            Label lblEtiqueta = new Label("Etiqueta (opcional):");
            lblEtiqueta.getStyleClass().add("bitacora-meta");
            chips.getChildren().add(lblEtiqueta);
            for (EtiquetaBitacora etiqueta : EtiquetaBitacora.values()) {
                ToggleButton chip = new ToggleButton(etiqueta.getTexto());
                chip.setUserData(etiqueta);
                chip.setToggleGroup(grupoEtiquetas);
                chip.getStyleClass().addAll("bitacora-chip", "bitacora-chip-" + etiqueta.name().toLowerCase());
                chip.setMinWidth(Region.USE_PREF_SIZE);
                chips.getChildren().add(chip);
            }

            txtTexto.setPromptText("¿Qué hay que recordar de este evento? Cómo eran los anfitriones, "
                    + "qué proveedores llevaron, qué pasó...");
            txtTexto.setWrapText(true);
            txtTexto.setPrefRowCount(3);
            txtTexto.getStyleClass().add("text-area-notas");
            txtTexto.textProperty().addListener((obs, a, b) -> lblError.setText(""));
            txtTexto.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER && e.isControlDown()) {
                    e.consume();
                    guardar();
                }
            });

            lblError.getStyleClass().add("bitacora-error");
            lblError.setWrapText(true);
            Label lblAtajo = new Label("Ctrl + Enter para guardar");
            lblAtajo.getStyleClass().add("bitacora-meta");
            Region espacio = new Region();
            HBox.setHgrow(espacio, Priority.ALWAYS);
            btnGuardar.getStyleClass().add("boton-azul");
            btnGuardar.setMinWidth(Region.USE_PREF_SIZE);
            btnGuardar.setOnAction(e -> guardar());
            btnCancelarEdicion.getStyleClass().add("boton-texto-gris");
            btnCancelarEdicion.setMinWidth(Region.USE_PREF_SIZE);
            btnCancelarEdicion.setOnAction(e -> limpiarFormulario());
            VBox avisos = new VBox(2, lblError, lblAtajo);
            HBox acciones = new HBox(10, avisos, espacio, btnCancelarEdicion, btnGuardar);
            acciones.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

            VBox form = new VBox(8, lblTituloForm, chips, txtTexto, acciones);
            form.getStyleClass().add("bitacora-formulario");
            return form;
        }

        private void recargar() {
            lista.getChildren().clear();
            List<AnotacionBitacoraDTO> anotaciones = bitacora.deCotizacion(cotizacionId);
            int n = anotaciones.size();
            lblCuantas.setText(n == 0 ? "ANOTACIONES" : n + (n == 1 ? " ANOTACIÓN" : " ANOTACIONES"));
            if (anotaciones.isEmpty()) {
                Label vacia = new Label("Todavía no hay anotaciones de este evento. Escribe la primera arriba.");
                vacia.getStyleClass().add("bitacora-vacia");
                vacia.setWrapText(true);
                lista.getChildren().add(vacia);
                return;
            }
            Long usuarioId = usuarioId();
            boolean esDueno = sesion.esDueno();
            for (AnotacionBitacoraDTO a : anotaciones) {
                boolean puede = BitacoraEventosUseCase.puedeModificar(a, usuarioId, esDueno);
                lista.getChildren().add(tarjeta(a,
                        puede ? () -> editar(a) : null,
                        puede ? () -> borrar(a) : null));
            }
        }

        private void guardar() {
            EtiquetaBitacora etiqueta = grupoEtiquetas.getSelectedToggle() != null
                    ? (EtiquetaBitacora) grupoEtiquetas.getSelectedToggle().getUserData() : null;
            try {
                if (editando == null) {
                    bitacora.agregar(cotizacionId, etiqueta, txtTexto.getText(), usuarioId());
                } else {
                    bitacora.editar(editando.getId(), etiqueta, txtTexto.getText(), usuarioId());
                }
                limpiarFormulario();
                recargar();
            } catch (Exception ex) {
                lblError.setText(ex.getMessage());
            }
        }

        private void editar(AnotacionBitacoraDTO a) {
            editando = a;
            txtTexto.setText(a.getTexto());
            grupoEtiquetas.getToggles().forEach(t -> t.setSelected(t.getUserData() == a.getEtiqueta()));
            lblTituloForm.setText("CORRIGIENDO UNA ANOTACIÓN");
            btnGuardar.setText("Guardar cambios");
            btnCancelarEdicion.setVisible(true);
            btnCancelarEdicion.setManaged(true);
            txtTexto.requestFocus();
            txtTexto.positionCaret(txtTexto.getLength());
        }

        private void borrar(AnotacionBitacoraDTO a) {
            String muestra = a.getTexto().length() > 140 ? a.getTexto().substring(0, 140) + "…" : a.getTexto();
            if (!confirmar("¿Borrar esta anotación?", muestra, "Borrar")) {
                return;
            }
            try {
                bitacora.borrar(a.getId(), usuarioId());
                if (editando != null && editando.getId().equals(a.getId())) {
                    limpiarFormulario();
                }
                recargar();
            } catch (Exception ex) {
                lblError.setText(ex.getMessage());
            }
        }

        private void limpiarFormulario() {
            editando = null;
            txtTexto.clear();
            if (grupoEtiquetas.getSelectedToggle() != null) {
                grupoEtiquetas.getSelectedToggle().setSelected(false);
            }
            lblError.setText("");
            lblTituloForm.setText("NUEVA ANOTACIÓN");
            btnGuardar.setText("Guardar anotación");
            btnCancelarEdicion.setVisible(false);
            btnCancelarEdicion.setManaged(false);
        }

        private boolean confirmar(String titulo, String detalle, String textoAceptar) {
            ButtonType aceptar = new ButtonType(textoAceptar, ButtonBar.ButtonData.OK_DONE);
            Alert alerta = new Alert(Alert.AlertType.CONFIRMATION, detalle, ButtonType.CANCEL, aceptar);
            alerta.initOwner(dialogo.getDialogPane().getScene().getWindow());
            alerta.setTitle("Bitácora del evento");
            alerta.setHeaderText(titulo);
            return alerta.showAndWait().orElse(ButtonType.CANCEL) == aceptar;
        }

        private Long usuarioId() {
            return sesion.getUsuarioAutenticado() != null ? sesion.getUsuarioAutenticado().getId() : null;
        }
    }
}
