package com.mycompany.presentacion.controllers;

import com.example.negocio.exception.CotizacionException;
import com.example.negocio.venta.usecase.CancelarVentaUseCase;
import com.example.negocio.venta.usecase.ConsultarVentasUseCase;
import com.example.negocio.venta.usecase.CorteCajaUseCase;
import com.example.negocio.venta.usecase.GenerarCorteCajaPdfUseCase;
import com.mycompany.common.dtos.CorteCajaDTO;
import com.mycompany.presentacion.utils.DialogoGuardarPdf;
import com.mycompany.presentacion.utils.ResumenCorteCaja;
import java.awt.Desktop;
import java.io.File;
import java.io.FileOutputStream;
import javafx.beans.property.SimpleStringProperty;
import javafx.event.ActionEvent;
import javafx.scene.control.Dialog;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.GridPane;
import com.example.negocio.venta.usecase.GestionarProductoUseCase;
import com.example.negocio.venta.usecase.RegistrarVentaUseCase;
import com.mycompany.common.dtos.DetalleVentaDTO;
import com.mycompany.common.dtos.ProductoDTO;
import com.mycompany.common.dtos.ReporteLogisticaSemanalDTO;
import com.mycompany.common.dtos.VentaDTO;
import com.mycompany.persistencia.enums.MetodoPago;
import com.mycompany.presentacion.config.RegistroErrores;
import com.mycompany.presentacion.context.SesionContext;
import com.mycompany.presentacion.utils.ModalHelper;
import com.mycompany.presentacion.utils.ViewSwitcher;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.stage.Modality;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Controller;

/**
 * Pantalla de ventas extra: se tocan los productos, se elige cómo pagó y se
 * registra. El total del día y los días anteriores solo los ve el dueño.
 *
 * Para vender hay que abrir la caja del día con su fondo; al final del día se hace el corte.
 */
@Controller
@Scope("prototype")
@RequiredArgsConstructor
public class VentasController {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final GestionarProductoUseCase gestionarProductoUseCase;
    private final RegistrarVentaUseCase registrarVentaUseCase;
    private final CancelarVentaUseCase cancelarVentaUseCase;
    private final ConsultarVentasUseCase consultarVentasUseCase;
    private final CorteCajaUseCase corteCajaUseCase;
    private final GenerarCorteCajaPdfUseCase corteCajaPdfUseCase;
    private final SesionContext sesionContext;

    @FXML private FlowPane panelProductos;
    @FXML private Label lblSinProductos;
    @FXML private VBox listaCarrito;
    @FXML private Label lblCarritoVacio;
    @FXML private Label lblTotal;
    @FXML private Label lblMensaje;
    @FXML private ToggleGroup grupoPago;
    @FXML private ToggleButton btnEfectivo;
    @FXML private ToggleButton btnTransferencia;
    @FXML private ToggleButton btnTarjeta;
    @FXML private Button btnRegistrar;
    @FXML private Button btnVaciar;
    @FXML private Label lblTituloVentas;
    @FXML private Label lblTotalDia;
    @FXML private DatePicker dpDia;
    @FXML private Label lblSinVentas;
    @FXML private VBox listaVentas;
    @FXML private VBox boxCaja;
    @FXML private Label lblCaja;
    @FXML private Label lblCajaDetalle;
    @FXML private Button btnCaja;

    /** Qué hace el botón de la caja ahora. */
    private enum AccionCaja { ABRIR, CORTE, VER }

    private AccionCaja accionCaja = AccionCaja.ABRIR;
    /** La caja abierta de hoy: sin ella no se vende. */
    private boolean puedeVender;
    /** El corte de hoy, si ya se hizo (para verlo). */
    private CorteCajaDTO corteDeHoy;

    /** Renglones de la venta en curso, por id de producto. */
    private final Map<Long, Renglon> carrito = new LinkedHashMap<>();

    private static final class Renglon {
        ProductoDTO producto;
        int cantidad;

        Renglon(ProductoDTO producto) {
            this.producto = producto;
        }

        double subtotal() {
            return Math.round(producto.getPrecio() * cantidad * 100.0) / 100.0;
        }
    }

    @FXML
    public void initialize() {
        btnEfectivo.setUserData(MetodoPago.EFECTIVO);
        btnTransferencia.setUserData(MetodoPago.TRANSFERENCIA);
        btnTarjeta.setUserData(MetodoPago.TARJETA);
        grupoPago.selectedToggleProperty().addListener((obs, anterior, nuevo) -> {
            // Siempre debe quedar un método elegido.
            if (nuevo == null && anterior != null) {
                anterior.setSelected(true);
            }
            pintarMetodos();
        });
        btnEfectivo.setSelected(true);
        pintarMetodos();

        boolean esDueno = sesionContext.esDueno();
        lblTotalDia.setVisible(esDueno);
        lblTotalDia.setManaged(esDueno);
        dpDia.setVisible(esDueno);
        dpDia.setManaged(esDueno);
        dpDia.setEditable(false);
        dpDia.setValue(LocalDate.now());
        dpDia.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate fecha, boolean vacio) {
                super.updateItem(fecha, vacio);
                setDisable(vacio || fecha.isAfter(LocalDate.now()));
            }
        });
        dpDia.valueProperty().addListener((obs, anterior, nuevo) -> {
            if (nuevo != null) {
                cargarVentas();
            }
        });

        cargarCaja();
        cargarProductos();
        cargarVentas();
    }

    // ─── Caja ───────────────────────────────────────────────────────────────

    /** Pinta el estado de la caja: abierta, cerrada, con el corte de hoy hecho o la de otro día pendiente. */
    private void cargarCaja() {
        LocalDate hoy = LocalDate.now();
        Optional<CorteCajaDTO> abierta;
        try {
            abierta = corteCajaUseCase.cajaAbierta();
        } catch (Exception e) {
            e.printStackTrace();
            RegistroErrores.avisar("No se pudo consultar la caja", e);
            abierta = Optional.empty();
        }
        corteDeHoy = null;
        boxCaja.getStyleClass().remove("caja-cerrada");
        btnCaja.getStyleClass().removeAll("boton-verde", "boton-azul", "boton-azul-claro");
        if (abierta.isPresent() && abierta.get().getFecha().equals(hoy)) {
            CorteCajaDTO caja = abierta.get();
            puedeVender = true;
            accionCaja = AccionCaja.CORTE;
            lblCaja.setText("Caja abierta desde las " + ResumenCorteCaja.hora(caja.getApertura()));
            int ventas = caja.getNumeroVentas();
            lblCajaDetalle.setText("Fondo " + dinero(caja.getFondoInicial()) + " · "
                    + ventas + (ventas == 1 ? " venta" : " ventas") + " hoy");
            btnCaja.setText("Hacer corte de caja");
            btnCaja.getStyleClass().add("boton-azul");
        } else if (abierta.isPresent()) {
            puedeVender = false;
            accionCaja = AccionCaja.CORTE;
            boxCaja.getStyleClass().add("caja-cerrada");
            lblCaja.setText("La caja del " + abierta.get().getFecha().format(FECHA) + " sigue abierta");
            lblCajaDetalle.setText("Haz ese corte para poder abrir la caja de hoy y vender.");
            btnCaja.setText("Hacer corte de esa caja");
            btnCaja.getStyleClass().add("boton-azul");
        } else {
            puedeVender = false;
            corteDeHoy = corteCajaUseCase.delDia(hoy).orElse(null);
            boxCaja.getStyleClass().add("caja-cerrada");
            if (corteDeHoy != null) {
                accionCaja = AccionCaja.VER;
                lblCaja.setText("Ya se hizo el corte de hoy");
                lblCajaDetalle.setText("Las ventas se registran a partir de mañana.");
                btnCaja.setText("Ver el corte de hoy");
                btnCaja.getStyleClass().add("boton-azul-claro");
            } else {
                accionCaja = AccionCaja.ABRIR;
                lblCaja.setText("Caja cerrada");
                lblCajaDetalle.setText("Ábrela con el efectivo con el que empieza para poder vender.");
                btnCaja.setText("Abrir caja");
                btnCaja.getStyleClass().add("boton-verde");
            }
        }
        actualizarCarrito();
    }

    @FXML
    private void accionCaja() {
        switch (accionCaja) {
            case ABRIR: abrirCaja(); break;
            case CORTE: hacerCorte(); break;
            case VER: if (corteDeHoy != null) mostrarCorte(corteCajaUseCase.detalle(corteDeHoy.getId())); break;
            default: break;
        }
    }

    private void abrirCaja() {
        dialogoMonto("Abrir caja",
                "¿Con cuánto efectivo empieza la caja? Es el fondo para dar cambio.",
                "FONDO INICIAL", false, "Abrir caja",
                (monto, nota) -> corteCajaUseCase.abrirCaja(monto, usuarioId()));
        cargarCaja();
    }

    /**
     * Con una diferencia mayor a esta (de más o de menos) se pide confirmar el efectivo contado:
     * casi siempre es un cero de más o de menos al escribirlo.
     */
    private static final double DIFERENCIA_PARA_CONFIRMAR = 200;

    private void hacerCorte() {
        CorteCajaDTO corte = dialogoMonto("Corte de caja",
                "Cuenta el efectivo que hay en la caja (billetes y monedas, con el fondo) y escribe el total.",
                "EFECTIVO CONTADO", true, "Hacer corte",
                (monto, nota) -> confirmarContado(monto)
                        ? corteCajaUseCase.hacerCorte(monto, nota, usuarioId())
                        : null);
        cargarCaja();
        cargarVentas();
        if (corte != null) {
            mostrarCorte(corte);
        }
    }

    /**
     * Si el contado se aleja mucho de lo que debe haber, pregunta antes de hacer el corte (que ya
     * no se puede repetir ese día). Devuelve si se hace el corte.
     */
    private boolean confirmarContado(double contado) {
        CorteCajaDTO abierta = corteCajaUseCase.cajaAbierta().orElse(null);
        if (abierta == null) {
            return true; // El caso de uso da el aviso.
        }
        double diferencia = Math.round((contado - abierta.getEfectivoEsperado()) * 100.0) / 100.0;
        if (Math.abs(diferencia) <= DIFERENCIA_PARA_CONFIRMAR) {
            return true;
        }
        ButtonType si = new ButtonType("Sí, hacer corte", ButtonBar.ButtonData.OK_DONE);
        ButtonType corregir = new ButtonType("Corregir", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirmar = new Alert(Alert.AlertType.WARNING, "", si, corregir);
        confirmar.setTitle("Revisa el efectivo contado");
        confirmar.setHeaderText("¿Seguro que contaste " + dinero(contado) + "?");
        confirmar.setContentText("Debería haber " + dinero(abierta.getEfectivoEsperado())
                + " (fondo " + dinero(abierta.getFondoInicial()) + " + ventas en efectivo "
                + dinero(abierta.getVentasEfectivo()) + ").\n\n"
                + (diferencia > 0 ? "Sobrarían " : "Faltarían ") + dinero(Math.abs(diferencia))
                + ". Revisa que no haya un cero de más o de menos: el corte de hoy ya no se puede repetir.");
        confirmar.initOwner(btnRegistrar.getScene().getWindow());
        return confirmar.showAndWait().filter(si::equals).isPresent();
    }

    /** Lo que hace el botón del diálogo; si devuelve nulo, el diálogo sigue abierto para corregir. */
    private interface AccionMonto {
        CorteCajaDTO aplicar(double monto, String nota);
    }

    /**
     * Pide un monto (y una nota si se indica). Si el caso de uso lo rechaza, el aviso sale en el
     * mismo diálogo. Devuelve lo que regresó la acción, o nulo si se canceló.
     */
    private CorteCajaDTO dialogoMonto(String titulo, String explicacion, String etiqueta, boolean conNota,
                                      String textoBoton, AccionMonto accion) {
        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle(titulo);
        dialogo.initOwner(btnRegistrar.getScene().getWindow());
        dialogo.getDialogPane().getStylesheets().add(getClass().getResource(ModalHelper.HOJA_ESTILOS).toExternalForm());
        ButtonType aceptar = new ButtonType(textoBoton, ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(aceptar, ButtonType.CANCEL);

        Label lblTitulo = new Label(titulo);
        lblTitulo.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        Label lblExplicacion = new Label(explicacion);
        lblExplicacion.setWrapText(true);
        lblExplicacion.setMaxWidth(380);
        lblExplicacion.setStyle("-fx-font-size: 13px; -fx-text-fill: #2c3e50;");
        TextField txtMonto = new TextField();
        txtMonto.getStyleClass().add("text-field-moderno");
        txtMonto.setPromptText("$0.00");
        txtMonto.setTextFormatter(new TextFormatter<>(cambio ->
                cambio.getControlNewText().matches("\\d{0,7}(\\.\\d{0,2})?") ? cambio : null));
        // La cantidad con formato de dinero mientras se escribe, para notar un cero de más.
        Label lblCantidad = new Label();
        lblCantidad.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #1a82b8;");
        txtMonto.textProperty().addListener((obs, anterior, texto) -> {
            String limpio = texto == null ? "" : texto.trim();
            lblCantidad.setText(limpio.isEmpty() || limpio.equals(".") ? "" : "= " + dinero(Double.parseDouble(limpio)));
        });
        TextField txtNota = new TextField();
        txtNota.getStyleClass().add("text-field-moderno");
        txtNota.setPromptText("Opcional");
        Label lblAviso = new Label();
        lblAviso.setWrapText(true);
        lblAviso.setMaxWidth(380);
        lblAviso.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #c0392b;");
        lblAviso.setVisible(false);
        lblAviso.setManaged(false);

        GridPane campos = new GridPane();
        campos.setHgap(10);
        campos.setVgap(4);
        Label lblMonto = new Label(etiqueta);
        lblMonto.getStyleClass().add("label-pequeno");
        campos.add(lblMonto, 0, 0);
        campos.add(txtMonto, 0, 1);
        campos.add(lblCantidad, 0, 2);
        txtMonto.setPrefWidth(150);
        if (conNota) {
            Label lblNota = new Label("NOTA");
            lblNota.getStyleClass().add("label-pequeno");
            campos.add(lblNota, 1, 0);
            campos.add(txtNota, 1, 1);
            txtNota.setPrefWidth(220);
        }

        VBox contenido = new VBox(10, lblTitulo, lblExplicacion, campos, lblAviso);
        contenido.setPadding(new Insets(16, 20, 6, 20));
        dialogo.getDialogPane().setContent(contenido);

        CorteCajaDTO[] resultado = new CorteCajaDTO[1];
        Button boton = (Button) dialogo.getDialogPane().lookupButton(aceptar);
        boton.addEventFilter(ActionEvent.ACTION, evento -> {
            String texto = txtMonto.getText() == null ? "" : txtMonto.getText().trim();
            try {
                if (texto.isEmpty() || texto.equals(".")) {
                    throw new CotizacionException("Escribe la cantidad (puede ser 0).");
                }
                resultado[0] = accion.aplicar(Double.parseDouble(texto), txtNota.getText());
                if (resultado[0] == null) {
                    // Se quiso corregir: el diálogo sigue abierto.
                    evento.consume();
                    javafx.application.Platform.runLater(txtMonto::requestFocus);
                }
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
        javafx.application.Platform.runLater(txtMonto::requestFocus);
        dialogo.showAndWait();
        return resultado[0];
    }

    /** El resumen de un corte (o de la caja abierta), con el botón para guardarlo en PDF. */
    private void mostrarCorte(CorteCajaDTO corte) {
        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle("Corte de caja");
        dialogo.initOwner(btnRegistrar.getScene().getWindow());
        dialogo.getDialogPane().getStylesheets().add(getClass().getResource(ModalHelper.HOJA_ESTILOS).toExternalForm());
        ButtonType guardar = new ButtonType("Guardar PDF", ButtonBar.ButtonData.LEFT);
        if (!corte.isAbierta()) {
            dialogo.getDialogPane().getButtonTypes().add(guardar);
        }
        dialogo.getDialogPane().getButtonTypes().add(new ButtonType("Cerrar", ButtonBar.ButtonData.CANCEL_CLOSE));

        Label lblTitulo = new Label(corte.isAbierta() ? "Caja abierta (todavía sin corte)" : "Corte de caja");
        lblTitulo.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #7f8c8d;");
        VBox contenido = new VBox(6, lblTitulo, ResumenCorteCaja.de(corte));
        contenido.setPadding(new Insets(16, 20, 6, 20));
        contenido.setPrefWidth(440);
        ScrollPane desplazable = new ScrollPane(contenido);
        desplazable.setFitToWidth(true);
        desplazable.setMaxHeight(560);
        desplazable.getStyleClass().add("scroll-pane");
        dialogo.getDialogPane().setContent(desplazable);

        if (!corte.isAbierta()) {
            Button botonGuardar = (Button) dialogo.getDialogPane().lookupButton(guardar);
            botonGuardar.addEventFilter(ActionEvent.ACTION, evento -> {
                evento.consume();
                guardarPdf(corte, dialogo.getDialogPane().getScene().getWindow());
            });
        }
        dialogo.showAndWait();
    }

    private void guardarPdf(CorteCajaDTO corte, javafx.stage.Window ventana) {
        File destino = DialogoGuardarPdf.elegir(ventana, "Guardar corte de caja PDF",
                corteCajaPdfUseCase.nombreArchivo(corte));
        if (destino == null) return;
        try {
            byte[] pdf = corteCajaPdfUseCase.generar(corte.getId());
            try (FileOutputStream salida = new FileOutputStream(destino)) {
                salida.write(pdf);
            }
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(destino);
            }
        } catch (CotizacionException e) {
            mostrarAlerta(Alert.AlertType.WARNING, e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            RegistroErrores.avisar("No se pudo guardar el corte en PDF", e);
        }
    }

    /** Historial de cortes de los últimos 3 meses. El dueño ve todos; el administrador, los suyos. */
    @FXML
    private void verCortes() {
        List<CorteCajaDTO> cortes;
        try {
            cortes = corteCajaUseCase.cortes(LocalDate.now().minusMonths(3), LocalDate.now(), usuarioId());
        } catch (CotizacionException e) {
            mostrarAlerta(Alert.AlertType.WARNING, e.getMessage());
            return;
        } catch (Exception e) {
            e.printStackTrace();
            RegistroErrores.avisar("No se pudieron cargar los cortes", e);
            return;
        }
        TableView<CorteCajaDTO> tabla = new TableView<>();
        tabla.setPlaceholder(new Label("Todavía no hay cortes de caja."));
        tabla.getColumns().add(columnaCorte("Día", 110, c -> c.getFecha().format(FECHA)));
        tabla.getColumns().add(columnaCorte("Total vendido", 110, c -> dinero(c.getTotalVendido())));
        tabla.getColumns().add(columnaCorte("Debe haber", 100, c -> dinero(c.getEfectivoEsperado())));
        tabla.getColumns().add(columnaCorte("Contado", 100, c -> c.isAbierta() ? "Abierta" : dinero(c.getEfectivoContado())));
        tabla.getColumns().add(columnaCorte("Diferencia", 110, c -> c.isAbierta() ? "—"
                : ResumenCorteCaja.dineroConSigno(c.getDiferencia()) + " " + c.getResultado().toLowerCase()));
        tabla.getColumns().add(columnaCorte("Hizo el corte", 190, c -> c.getUsuarioCierre() != null ? c.getUsuarioCierre() : "—"));
        tabla.getItems().setAll(cortes);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabla.setPrefSize(760, 400);
        tabla.setRowFactory(t -> {
            TableRow<CorteCajaDTO> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !fila.isEmpty()) {
                    mostrarCorte(corteCajaUseCase.detalle(fila.getItem().getId()));
                }
            });
            return fila;
        });

        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle("Cortes de caja");
        dialogo.initOwner(btnRegistrar.getScene().getWindow());
        dialogo.getDialogPane().getStylesheets().add(getClass().getResource(ModalHelper.HOJA_ESTILOS).toExternalForm());
        ButtonType ver = new ButtonType("Ver corte", ButtonBar.ButtonData.LEFT);
        dialogo.getDialogPane().getButtonTypes().addAll(ver, new ButtonType("Cerrar", ButtonBar.ButtonData.CANCEL_CLOSE));
        Button botonVer = (Button) dialogo.getDialogPane().lookupButton(ver);
        botonVer.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        botonVer.addEventFilter(ActionEvent.ACTION, evento -> {
            evento.consume();
            mostrarCorte(corteCajaUseCase.detalle(tabla.getSelectionModel().getSelectedItem().getId()));
        });

        Label lblTitulo = new Label("Cortes de caja de los últimos 3 meses");
        lblTitulo.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        Label lblAyuda = new Label(sesionContext.esDueno()
                ? "Doble clic en un día para ver su corte."
                : "Aquí salen las cajas que abriste o cortaste. Doble clic en un día para ver su corte.");
        lblAyuda.getStyleClass().add("caja-detalle");
        VBox contenido = new VBox(8, lblTitulo, lblAyuda, tabla);
        contenido.setPadding(new Insets(16, 20, 6, 20));
        dialogo.getDialogPane().setContent(contenido);
        dialogo.setResizable(true);
        dialogo.showAndWait();
    }

    private static TableColumn<CorteCajaDTO, String> columnaCorte(String titulo, double ancho,
            java.util.function.Function<CorteCajaDTO, String> valor) {
        TableColumn<CorteCajaDTO, String> columna = new TableColumn<>(titulo);
        columna.setPrefWidth(ancho);
        columna.setSortable(false);
        columna.setCellValueFactory(c -> new SimpleStringProperty(valor.apply(c.getValue())));
        return columna;
    }

    private Long usuarioId() {
        return sesionContext.getUsuarioAutenticado() != null ? sesionContext.getUsuarioAutenticado().getId() : null;
    }

    // ─── Productos ──────────────────────────────────────────────────────────

    private void cargarProductos() {
        List<ProductoDTO> productos = gestionarProductoUseCase.obtenerProductosActivos();
        panelProductos.getChildren().clear();
        for (ProductoDTO producto : productos) {
            panelProductos.getChildren().add(botonProducto(producto));
        }
        lblSinProductos.setVisible(productos.isEmpty());
        lblSinProductos.setManaged(productos.isEmpty());

        // La venta en curso sigue a los cambios del catálogo (precio, nombre o baja).
        Map<Long, ProductoDTO> porId = new LinkedHashMap<>();
        productos.forEach(p -> porId.put(p.getId(), p));
        carrito.keySet().removeIf(id -> !porId.containsKey(id));
        carrito.forEach((id, renglon) -> renglon.producto = porId.get(id));
        actualizarCarrito();
    }

    private Button botonProducto(ProductoDTO producto) {
        // Agotado: se ve en gris (no deslavado) y no se puede tocar.
        String color = producto.isAgotado() ? "#95a5a6" : "#1a82b8";
        Label nombre = new Label(producto.getNombre());
        nombre.setWrapText(true);
        nombre.setTextAlignment(TextAlignment.CENTER);
        nombre.setMaxWidth(134);
        nombre.setAlignment(Pos.CENTER);
        // Opacidad completa: desactivado (agotado) se lee igual, solo en gris.
        nombre.setStyle("-fx-opacity: 1; -fx-font-weight: bold; -fx-text-fill: " + color + ";");
        Label precio = new Label(dinero(producto.getPrecio()));
        precio.setStyle("-fx-opacity: 1; -fx-font-weight: bold; -fx-text-fill: " + color + ";");
        VBox contenido = new VBox(1, nombre, precio);
        contenido.setAlignment(Pos.CENTER);
        if (!producto.isSinContar()) {
            // Cuántas quedan: rojo si se acabó, naranja si quedan pocas.
            Label existencia = new Label(producto.getTextoExistencia());
            existencia.setStyle("-fx-opacity: 1; -fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: "
                    + ProductosModalController.colorExistencia(producto) + ";");
            contenido.getChildren().add(existencia);
        }

        Button boton = new Button();
        boton.setGraphic(contenido);
        boton.getStyleClass().add("boton-azul-claro");
        boton.setAlignment(Pos.CENTER);
        // Alto para nombres de hasta tres renglones, con el precio y lo que queda.
        boton.setPrefSize(150, 100);
        boton.setDisable(producto.isAgotado());
        boton.setStyle("-fx-padding: 6 8 6 8;"
                + (producto.isAgotado() ? " -fx-opacity: 1; -fx-background-color: #f4f6f7;" : ""));
        boton.setOnAction(e -> cambiarCantidad(producto, 1));
        return boton;
    }

    @FXML
    private void abrirProductos() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass()
                    .getResource("/com/mycompany/presentacion/views/ProductosModal.fxml"));
            loader.setControllerFactory(ViewSwitcher.getSpringContext()::getBean);
            Parent root = loader.load();

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.initOwner(btnRegistrar.getScene().getWindow());
            ModalHelper.mostrarModal(root, "Productos", stage);
            cargarProductos();
        } catch (Exception e) {
            e.printStackTrace();
            RegistroErrores.avisar("No se pudo abrir la ventana de productos", e);
        }
    }

    // ─── Venta en curso ─────────────────────────────────────────────────────

    private void cambiarCantidad(ProductoDTO producto, int cambio) {
        Renglon renglon = carrito.computeIfAbsent(producto.getId(), id -> new Renglon(producto));
        int nueva = renglon.cantidad + cambio;
        if (nueva > RegistrarVentaUseCase.CANTIDAD_MAXIMA) {
            return;
        }
        Integer existencia = renglon.producto.getExistencia();
        if (cambio > 0 && existencia != null && nueva > existencia) {
            if (renglon.cantidad <= 0) {
                carrito.remove(producto.getId());
            }
            mostrarAviso(existencia <= 0 ? "Ya no hay " + producto.getNombre() + "."
                    : "Solo quedan " + existencia + " de " + producto.getNombre() + ".");
            return;
        }
        renglon.cantidad = nueva;
        if (renglon.cantidad <= 0) {
            carrito.remove(producto.getId());
        }
        actualizarCarrito();
    }

    private void actualizarCarrito() {
        listaCarrito.getChildren().clear();
        double total = 0.0;
        for (Renglon renglon : carrito.values()) {
            listaCarrito.getChildren().add(filaCarrito(renglon));
            total += renglon.subtotal();
        }
        boolean vacio = carrito.isEmpty();
        lblCarritoVacio.setVisible(vacio);
        lblCarritoVacio.setManaged(vacio);
        lblTotal.setText(dinero(total));
        // Sin la caja de hoy abierta no se vende.
        btnRegistrar.setDisable(vacio || !puedeVender);
        btnVaciar.setDisable(vacio);
        ocultarMensaje();
    }

    private HBox filaCarrito(Renglon renglon) {
        Label nombre = new Label(renglon.producto.getNombre());
        nombre.setWrapText(true);
        nombre.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        Label precio = new Label(dinero(renglon.subtotal()));
        precio.setStyle("-fx-font-size: 13px; -fx-text-fill: #7f8c8d;");
        VBox texto = new VBox(1, nombre, precio);
        HBox.setHgrow(texto, Priority.ALWAYS);
        texto.setMaxWidth(Double.MAX_VALUE);

        Button menos = botonCantidad("−");
        menos.setOnAction(e -> cambiarCantidad(renglon.producto, -1));
        Label cantidad = new Label(String.valueOf(renglon.cantidad));
        cantidad.setAlignment(Pos.CENTER);
        cantidad.setMinWidth(34);
        cantidad.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        Button mas = botonCantidad("+");
        mas.setOnAction(e -> cambiarCantidad(renglon.producto, 1));

        HBox fila = new HBox(6, texto, menos, cantidad, mas);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.setPadding(new Insets(0, 8, 0, 0));
        return fila;
    }

    private static Button botonCantidad(String texto) {
        Button boton = new Button(texto);
        boton.getStyleClass().add("boton-azul-claro");
        boton.setMinSize(36, 36);
        boton.setPrefSize(36, 36);
        boton.setStyle("-fx-font-size: 16px; -fx-padding: 0;");
        return boton;
    }

    private void pintarMetodos() {
        for (ToggleButton boton : List.of(btnEfectivo, btnTransferencia, btnTarjeta)) {
            boton.setStyle((boton.isSelected()
                    ? "-fx-background-color: #1a82b8; -fx-text-fill: white;"
                    : "-fx-background-color: #ecf0f1; -fx-text-fill: #2c3e50;")
                    + " -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 9 8 9 8; -fx-cursor: hand;");
        }
    }

    @FXML
    private void vaciarVenta() {
        carrito.clear();
        btnEfectivo.setSelected(true);
        actualizarCarrito();
    }

    @FXML
    private void registrarVenta() {
        if (carrito.isEmpty()) {
            return;
        }
        List<DetalleVentaDTO> productos = new ArrayList<>();
        for (Renglon renglon : carrito.values()) {
            DetalleVentaDTO detalle = new DetalleVentaDTO();
            detalle.setProductoId(renglon.producto.getId());
            detalle.setCantidad(renglon.cantidad);
            productos.add(detalle);
        }
        MetodoPago metodo = (MetodoPago) grupoPago.getSelectedToggle().getUserData();
        try {
            VentaDTO venta = registrarVentaUseCase.registrarVenta(
                    productos, metodo, sesionContext.getUsuarioAutenticado().getId());
            vaciarVenta();
            cargarProductos();
            cargarCaja();
            if (!LocalDate.now().equals(dpDia.getValue())) {
                dpDia.setValue(LocalDate.now());
            } else {
                cargarVentas();
            }
            mostrarMensaje("Venta registrada por " + dinero(venta.getTotal()) + ".");
        } catch (CotizacionException e) {
            mostrarAlerta(Alert.AlertType.WARNING, e.getMessage());
            cargarProductos();
            cargarCaja();
        } catch (Exception e) {
            e.printStackTrace();
            RegistroErrores.avisar("No se pudo registrar la venta", e);
        }
    }

    private void mostrarMensaje(String texto) {
        lblMensaje.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #27ae60;");
        lblMensaje.setText(texto);
        lblMensaje.setVisible(true);
        lblMensaje.setManaged(true);
    }

    /** Un aviso en rojo debajo del total (por ejemplo, que ya no hay piezas). */
    private void mostrarAviso(String texto) {
        lblMensaje.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #c0392b;");
        lblMensaje.setText(texto);
        lblMensaje.setVisible(true);
        lblMensaje.setManaged(true);
    }

    private void ocultarMensaje() {
        lblMensaje.setVisible(false);
        lblMensaje.setManaged(false);
    }

    // ─── Ventas del día ─────────────────────────────────────────────────────

    private LocalDate diaMostrado() {
        // El administrador solo ve las ventas de hoy.
        return sesionContext.esDueno() && dpDia.getValue() != null ? dpDia.getValue() : LocalDate.now();
    }

    private void cargarVentas() {
        LocalDate dia = diaMostrado();
        List<VentaDTO> ventas = consultarVentasUseCase.obtenerVentasDelDia(dia);

        lblTituloVentas.setText(dia.equals(LocalDate.now()) ? "Ventas de hoy" : "Ventas del " + dia.format(FECHA));
        listaVentas.getChildren().clear();
        for (VentaDTO venta : ventas) {
            listaVentas.getChildren().add(filaVenta(venta));
        }
        lblSinVentas.setVisible(ventas.isEmpty());
        lblSinVentas.setManaged(ventas.isEmpty());

        double total = ventas.stream().filter(v -> !v.isCancelada()).mapToDouble(VentaDTO::getTotal).sum();
        lblTotalDia.setText("Total: " + dinero(total));
    }

    private HBox filaVenta(VentaDTO venta) {
        String colorTexto = venta.isCancelada() ? "#b2b2b2" : "#2c3e50";

        Label hora = new Label(ReporteLogisticaSemanalDTO.horaTexto(venta.getFechaHora().toLocalTime()));
        hora.setMinWidth(70);
        hora.setStyle("-fx-font-size: 13px; -fx-text-fill: #7f8c8d;");

        Label productos = new Label(venta.getResumen());
        productos.setWrapText(true);
        productos.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(productos, Priority.ALWAYS);
        productos.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: " + colorTexto + ";");

        Label metodo = new Label(nombreMetodo(venta.getMetodoPago()));
        metodo.setMinWidth(Region.USE_PREF_SIZE);
        metodo.setStyle("-fx-font-size: 12px; -fx-text-fill: #7f8c8d;");

        Label total = new Label(dinero(venta.getTotal()));
        total.setMinWidth(80);
        total.setAlignment(Pos.CENTER_RIGHT);
        total.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: " + colorTexto + ";");

        HBox fila = new HBox(10, hora, productos, metodo, total);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.setPadding(new Insets(3, 8, 3, 0));
        if (!venta.isCancelada() && venta.isEnCorteHecho()) {
            // Ya entró en un corte: no se puede cancelar.
            Label enCorte = new Label("En corte");
            enCorte.setMinWidth(76);
            enCorte.setAlignment(Pos.CENTER);
            enCorte.setStyle("-fx-font-size: 12px; -fx-text-fill: #95a5a6;");
            fila.getChildren().add(enCorte);
        } else if (venta.isCancelada()) {
            Label cancelada = new Label("Cancelada");
            cancelada.setMinWidth(76);
            cancelada.setAlignment(Pos.CENTER);
            cancelada.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #e74c3c;");
            fila.getChildren().add(cancelada);
        } else {
            Button cancelar = new Button("Cancelar");
            cancelar.setMinWidth(76);
            cancelar.getStyleClass().add("boton-texto-rojo");
            cancelar.setOnAction(e -> cancelarVenta(venta));
            fila.getChildren().add(cancelar);
        }
        return fila;
    }

    private void cancelarVenta(VentaDTO venta) {
        ButtonType si = new ButtonType("Sí, cancelar venta", ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("No", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION, "", si, no);
        confirmar.setTitle("Cancelar venta");
        confirmar.setHeaderText("¿Cancelar esta venta de " + dinero(venta.getTotal()) + "?");
        confirmar.setContentText(venta.getResumen()
                + "\n\nSeguirá en la lista como cancelada, ya no contará en los ingresos y sus piezas regresarán al inventario.");
        Optional<ButtonType> respuesta = confirmar.showAndWait();
        if (respuesta.isEmpty() || respuesta.get() != si) {
            return;
        }
        try {
            cancelarVentaUseCase.cancelarVenta(venta.getId(), sesionContext.getUsuarioAutenticado().getId());
        } catch (CotizacionException e) {
            mostrarAlerta(Alert.AlertType.WARNING, e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            RegistroErrores.avisar("No se pudo cancelar la venta", e);
        }
        cargarProductos();
        cargarCaja();
        cargarVentas();
    }

    private void mostrarAlerta(Alert.AlertType tipo, String mensaje) {
        Alert alert = new Alert(tipo);
        alert.setTitle("Ventas");
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }

    private static String nombreMetodo(MetodoPago metodo) {
        switch (metodo) {
            case EFECTIVO: return "Efectivo";
            case TRANSFERENCIA: return "Transferencia";
            case TARJETA: return "Tarjeta";
            default: return metodo.name();
        }
    }

    private static String dinero(double monto) {
        return String.format("$%,.2f", monto);
    }
}
