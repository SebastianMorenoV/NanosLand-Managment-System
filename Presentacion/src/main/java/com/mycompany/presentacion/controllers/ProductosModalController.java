package com.mycompany.presentacion.controllers;

import com.example.negocio.exception.CotizacionException;
import com.example.negocio.venta.usecase.GestionarProductoUseCase;
import com.example.negocio.venta.usecase.InventarioProductosUseCase;
import com.mycompany.common.dtos.MovimientoInventarioDTO;
import com.mycompany.common.dtos.ProductoDTO;
import com.mycompany.presentacion.config.RegistroErrores;
import com.mycompany.presentacion.context.SesionContext;
import com.mycompany.presentacion.utils.ModalHelper;
import java.time.format.DateTimeFormatter;
import javafx.beans.property.SimpleStringProperty;
import javafx.event.ActionEvent;
import javafx.scene.control.Dialog;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;
import java.util.List;
import java.util.Optional;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Controller;

/**
 * Alta, edición y baja de los productos que se venden aparte de los eventos, y su existencia:
 * surtir, contar y ver los movimientos de cada uno.
 */
@Controller
@Scope("prototype")
@RequiredArgsConstructor
public class ProductosModalController {

    private final GestionarProductoUseCase gestionarProductoUseCase;
    private final InventarioProductosUseCase inventarioUseCase;
    private final SesionContext sesionContext;

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy h:mm a",
        new java.util.Locale("es", "MX"));

    @FXML private Label lblFormulario;
    @FXML private TextField txtNombre;
    @FXML private TextField txtPrecio;
    @FXML private VBox boxExistenciaInicial;
    @FXML private TextField txtExistenciaInicial;
    @FXML private TextField txtMinimo;
    @FXML private Label lblAyudaExistencia;
    @FXML private Label lblError;
    @FXML private Button btnGuardar;
    @FXML private Button btnCancelarEdicion;
    @FXML private Label lblSinProductos;
    @FXML private VBox listaProductos;

    private ProductoDTO enEdicion;

    @FXML
    public void initialize() {
        txtPrecio.setTextFormatter(new TextFormatter<>(cambio ->
                cambio.getControlNewText().matches("\\d{0,7}(\\.\\d{0,2})?") ? cambio : null));
        soloPiezas(txtExistenciaInicial);
        soloPiezas(txtMinimo);
        cargarProductos();
    }

    private void cargarProductos() {
        List<ProductoDTO> productos = gestionarProductoUseCase.obtenerProductosActivos();
        listaProductos.getChildren().clear();
        for (ProductoDTO producto : productos) {
            listaProductos.getChildren().add(filaProducto(producto));
        }
        lblSinProductos.setVisible(productos.isEmpty());
        lblSinProductos.setManaged(productos.isEmpty());
    }

    private HBox filaProducto(ProductoDTO producto) {
        Label nombre = new Label(producto.getNombre());
        nombre.setWrapText(true);
        nombre.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(nombre, Priority.ALWAYS);
        nombre.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        Label precio = new Label(String.format("$%,.2f", producto.getPrecio()));
        precio.setMinWidth(80);
        precio.setAlignment(Pos.CENTER_RIGHT);
        precio.setStyle("-fx-font-size: 14px; -fx-text-fill: #2c3e50;");

        Label existencia = new Label(producto.getTextoExistencia());
        existencia.setMinWidth(90);
        existencia.setAlignment(Pos.CENTER_RIGHT);
        existencia.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: " + colorExistencia(producto) + ";");

        Button surtir = botonFila("Surtir", "boton-azul-claro");
        surtir.setOnAction(e -> surtir(producto));
        // Sin contar no se surte: primero se cuenta (el espacio se queda para que no se muevan las columnas).
        surtir.setVisible(!producto.isSinContar());
        Button contar = botonFila("Contar", "boton-azul-claro");
        contar.setOnAction(e -> contar(producto));
        Button historial = botonFila("Movimientos", "boton-texto-gris");
        historial.setOnAction(e -> verMovimientos(producto));

        Button editar = botonFila("Editar", "boton-azul-claro");
        editar.setOnAction(e -> empezarEdicion(producto));

        Button quitar = botonFila("Quitar", "boton-texto-rojo");
        quitar.setOnAction(e -> quitarProducto(producto));

        HBox fila = new HBox(8, nombre, precio, existencia, surtir, contar, historial, editar, quitar);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.setPadding(new Insets(3, 8, 3, 0));
        return fila;
    }

    private static Button botonFila(String texto, String estilo) {
        Button boton = new Button(texto);
        boton.setMinWidth(Region.USE_PREF_SIZE);
        boton.getStyleClass().add(estilo);
        return boton;
    }

    /** Rojo si se acabó, naranja si quedan pocos, gris si no se cuenta. */
    static String colorExistencia(ProductoDTO producto) {
        if (producto.isSinContar()) return "#95a5a6";
        if (producto.isAgotado()) return "#c0392b";
        if (producto.isQuedanPocos()) return "#d35400";
        return "#27ae60";
    }

    private void empezarEdicion(ProductoDTO producto) {
        enEdicion = producto;
        lblFormulario.setText("Editar producto");
        txtNombre.setText(producto.getNombre());
        txtPrecio.setText(String.format(java.util.Locale.ROOT, "%.2f", producto.getPrecio()));
        txtMinimo.setText(producto.getExistenciaMinima() != null ? String.valueOf(producto.getExistenciaMinima()) : "");
        // Las piezas no se editan aquí: se surte o se cuenta, para que quede el movimiento.
        mostrarExistenciaInicial(false);
        btnGuardar.setText("Guardar cambios");
        btnCancelarEdicion.setVisible(true);
        btnCancelarEdicion.setManaged(true);
        ocultarError();
        txtNombre.requestFocus();
    }

    @FXML
    private void cancelarEdicion() {
        enEdicion = null;
        lblFormulario.setText("Agregar producto");
        txtNombre.clear();
        txtPrecio.clear();
        txtExistenciaInicial.clear();
        txtMinimo.clear();
        mostrarExistenciaInicial(true);
        btnGuardar.setText("Agregar");
        btnCancelarEdicion.setVisible(false);
        btnCancelarEdicion.setManaged(false);
        ocultarError();
    }

    @FXML
    private void guardar() {
        String textoPrecio = txtPrecio.getText() == null ? "" : txtPrecio.getText().trim();
        double precio;
        try {
            precio = textoPrecio.isEmpty() || textoPrecio.equals(".") ? 0 : Double.parseDouble(textoPrecio);
        } catch (NumberFormatException e) {
            mostrarError("Escribe un precio válido.");
            return;
        }
        Integer minimo = piezas(txtMinimo);
        try {
            if (enEdicion == null) {
                gestionarProductoUseCase.crearProducto(txtNombre.getText(), precio, piezas(txtExistenciaInicial),
                        minimo, usuarioId());
            } else {
                gestionarProductoUseCase.actualizarProducto(enEdicion.getId(), txtNombre.getText(), precio, minimo);
            }
            cancelarEdicion();
            cargarProductos();
            txtNombre.requestFocus();
        } catch (CotizacionException e) {
            mostrarError(e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            RegistroErrores.avisar("No se pudo guardar el producto", e);
        }
    }

    private void quitarProducto(ProductoDTO producto) {
        ButtonType si = new ButtonType("Sí, quitar", ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("No", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION, "", si, no);
        confirmar.setTitle("Quitar producto");
        confirmar.setHeaderText("¿Quitar \"" + producto.getNombre() + "\"?");
        confirmar.setContentText("Ya no aparecerá para vender. Las ventas anteriores no cambian.");
        Optional<ButtonType> respuesta = confirmar.showAndWait();
        if (respuesta.isEmpty() || respuesta.get() != si) {
            return;
        }
        try {
            gestionarProductoUseCase.eliminarProducto(producto.getId());
            if (enEdicion != null && enEdicion.getId().equals(producto.getId())) {
                cancelarEdicion();
            }
            cargarProductos();
        } catch (CotizacionException e) {
            mostrarError(e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            RegistroErrores.avisar("No se pudo quitar el producto", e);
        }
    }

    private void mostrarExistenciaInicial(boolean visible) {
        boxExistenciaInicial.setVisible(visible);
        boxExistenciaInicial.setManaged(visible);
        lblAyudaExistencia.setVisible(visible);
        lblAyudaExistencia.setManaged(visible);
    }

    private Long usuarioId() {
        return sesionContext.getUsuarioAutenticado() != null ? sesionContext.getUsuarioAutenticado().getId() : null;
    }

    /** Solo números enteros, hasta 5 cifras. */
    private static void soloPiezas(TextField campo) {
        campo.setTextFormatter(new TextFormatter<>(cambio ->
                cambio.getControlNewText().matches("\\d{0,5}") ? cambio : null));
    }

    /** Las piezas escritas, o nulo si el campo está vacío. */
    private static Integer piezas(TextField campo) {
        String texto = campo.getText() == null ? "" : campo.getText().trim();
        return texto.isEmpty() ? null : Integer.valueOf(texto);
    }

    // ─── Existencia ─────────────────────────────────────────────────────────

    /** Llegó mercancía: cuántas piezas y una nota opcional. */
    private void surtir(ProductoDTO producto) {
        dialogoPiezas(producto, "Surtir " + producto.getNombre(),
                "Ahora: " + producto.getTextoExistencia().toLowerCase() + ". ¿Cuántas piezas llegaron?",
                "PIEZAS QUE LLEGARON", "Surtir",
                (piezas, nota) -> inventarioUseCase.surtir(producto.getId(), piezas, nota, usuarioId()));
    }

    /** Se contaron las piezas: cuántas hay de verdad. */
    private void contar(ProductoDTO producto) {
        String ahora = producto.isSinContar()
                ? "Todavía no se cuenta: desde ahora se llevará la cuenta de sus piezas."
                : "El sistema dice que hay " + producto.getExistencia() + ". ¿Cuántas contaste?";
        dialogoPiezas(producto, "Contar " + producto.getNombre(), ahora, "PIEZAS CONTADAS", "Guardar conteo",
                (piezas, nota) -> inventarioUseCase.contar(producto.getId(), piezas, nota, usuarioId()));
    }

    private interface AccionPiezas {
        void aplicar(int piezas, String nota);
    }

    /** Pide piezas y nota; si el caso de uso rechaza el dato, el aviso sale en el mismo diálogo. */
    private void dialogoPiezas(ProductoDTO producto, String titulo, String explicacion, String etiqueta,
                               String textoBoton, AccionPiezas accion) {
        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle(titulo);
        dialogo.setHeaderText(null);
        dialogo.initOwner(txtNombre.getScene().getWindow());
        dialogo.getDialogPane().getStylesheets().add(getClass().getResource(ModalHelper.HOJA_ESTILOS).toExternalForm());
        ButtonType aceptar = new ButtonType(textoBoton, ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(aceptar, ButtonType.CANCEL);

        Label lblTitulo = new Label(titulo);
        lblTitulo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        Label lblExplicacion = new Label(explicacion);
        lblExplicacion.setWrapText(true);
        lblExplicacion.setMaxWidth(360);
        lblExplicacion.setStyle("-fx-font-size: 13px; -fx-text-fill: #2c3e50;");
        TextField txtPiezas = new TextField();
        txtPiezas.getStyleClass().add("text-field-moderno");
        soloPiezas(txtPiezas);
        TextField txtNota = new TextField();
        txtNota.getStyleClass().add("text-field-moderno");
        txtNota.setPromptText("Opcional");
        Label lblAviso = new Label();
        lblAviso.setWrapText(true);
        lblAviso.setMaxWidth(360);
        lblAviso.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #c0392b;");
        lblAviso.setVisible(false);
        lblAviso.setManaged(false);

        GridPane campos = new GridPane();
        campos.setHgap(10);
        campos.setVgap(4);
        Label lblPiezas = new Label(etiqueta);
        lblPiezas.getStyleClass().add("label-pequeno");
        Label lblNota = new Label("NOTA");
        lblNota.getStyleClass().add("label-pequeno");
        campos.add(lblPiezas, 0, 0);
        campos.add(txtPiezas, 0, 1);
        campos.add(lblNota, 1, 0);
        campos.add(txtNota, 1, 1);
        txtPiezas.setPrefWidth(130);
        txtNota.setPrefWidth(220);

        VBox contenido = new VBox(10, lblTitulo, lblExplicacion, campos, lblAviso);
        contenido.setPadding(new Insets(16, 20, 6, 20));
        dialogo.getDialogPane().setContent(contenido);

        Button boton = (Button) dialogo.getDialogPane().lookupButton(aceptar);
        boton.addEventFilter(ActionEvent.ACTION, evento -> {
            Integer piezas = piezas(txtPiezas);
            try {
                if (piezas == null) {
                    throw new CotizacionException("Escribe cuántas piezas.");
                }
                accion.aplicar(piezas, txtNota.getText());
            } catch (CotizacionException e) {
                lblAviso.setText(e.getMessage());
                lblAviso.setVisible(true);
                lblAviso.setManaged(true);
                dialogo.getDialogPane().getScene().getWindow().sizeToScene();
                evento.consume();
            } catch (Exception e) {
                e.printStackTrace();
                RegistroErrores.avisar("No se pudo guardar", e);
                evento.consume();
            }
        });
        javafx.application.Platform.runLater(txtPiezas::requestFocus);
        dialogo.showAndWait();
        cargarProductos();
    }

    /** Historial de un producto: qué entró, qué salió y quién. */
    private void verMovimientos(ProductoDTO producto) {
        List<MovimientoInventarioDTO> movimientos;
        try {
            movimientos = inventarioUseCase.movimientos(producto.getId());
        } catch (Exception e) {
            e.printStackTrace();
            RegistroErrores.avisar("No se pudieron cargar los movimientos", e);
            return;
        }
        TableView<MovimientoInventarioDTO> tabla = new TableView<>();
        tabla.setPlaceholder(new Label("Todavía no hay movimientos de este producto."));
        tabla.getColumns().add(columna("Fecha", 150, m -> m.getFechaHora().format(FECHA_HORA)));
        tabla.getColumns().add(columna("Qué pasó", 260, MovimientoInventarioDTO::getDescripcion));
        tabla.getColumns().add(columna("Piezas", 70, MovimientoInventarioDTO::getCantidadTexto));
        tabla.getColumns().add(columna("Quedaron", 80, m -> String.valueOf(m.getExistenciaResultante())));
        tabla.getColumns().add(columna("Quién", 180, m -> m.getUsuario() != null ? m.getUsuario() : "—"));
        tabla.getItems().setAll(movimientos);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabla.setPrefSize(760, 420);

        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle("Movimientos de " + producto.getNombre());
        dialogo.initOwner(txtNombre.getScene().getWindow());
        dialogo.getDialogPane().getStylesheets().add(getClass().getResource(ModalHelper.HOJA_ESTILOS).toExternalForm());
        dialogo.getDialogPane().getButtonTypes().add(new ButtonType("Cerrar", ButtonBar.ButtonData.CANCEL_CLOSE));
        Label lblTitulo = new Label("Movimientos de " + producto.getNombre() + " · " + producto.getTextoExistencia());
        lblTitulo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        VBox contenido = new VBox(10, lblTitulo, tabla);
        contenido.setPadding(new Insets(16, 20, 6, 20));
        dialogo.getDialogPane().setContent(contenido);
        dialogo.setResizable(true);
        dialogo.showAndWait();
    }

    private static TableColumn<MovimientoInventarioDTO, String> columna(String titulo, double ancho,
            java.util.function.Function<MovimientoInventarioDTO, String> valor) {
        TableColumn<MovimientoInventarioDTO, String> columna = new TableColumn<>(titulo);
        columna.setPrefWidth(ancho);
        columna.setSortable(false);
        columna.setCellValueFactory(c -> new SimpleStringProperty(valor.apply(c.getValue())));
        return columna;
    }

    private void mostrarError(String mensaje) {
        lblError.setText(mensaje);
        lblError.setVisible(true);
        lblError.setManaged(true);
    }

    private void ocultarError() {
        lblError.setVisible(false);
        lblError.setManaged(false);
    }

    @FXML
    private void cerrar() {
        ((Stage) txtNombre.getScene().getWindow()).close();
    }
}
