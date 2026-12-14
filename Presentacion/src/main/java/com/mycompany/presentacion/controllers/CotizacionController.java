package com.mycompany.presentacion.controllers;

import com.example.negocio.agenda.usecase.VerificarDisponibilidadTurnoUseCase;
import com.example.negocio.catalogo.usecase.ConsultarCatalogoUseCase;
import com.example.negocio.bitacora.usecase.BitacoraEventosUseCase;
import com.example.negocio.cliente.usecase.BuscarClienteUseCase;
import com.example.negocio.cotizacion.usecase.EliminarCotizacionUseCase;
import com.example.negocio.cotizacion.usecase.CalcularTotalCotizacionUseCase;
import com.example.negocio.cotizacion.usecase.CrearCotizacionUseCase;
import com.example.negocio.cotizacion.usecase.ExtrasCotizacion;
import com.example.negocio.cotizacion.usecase.GenerarComprobanteUseCase;
import com.example.negocio.cotizacion.usecase.GenerarContratoUseCase;
import com.example.negocio.cotizacion.usecase.ListarCotizacionesUseCase;
import com.example.negocio.cotizacion.usecase.MejorasCotizacion;
import com.example.negocio.cotizacion.usecase.RegistrarAnticipoUseCase;
import com.example.negocio.cotizacion.usecase.ModificarCotizacionUseCase;
import com.example.negocio.cotizacion.usecase.TotalCotizacion;
import com.example.negocio.evento.usecase.HorarioEvento;
import com.example.negocio.exception.CotizacionException;
import com.example.negocio.precio.CalcularPrecioPaqueteUseCase;
import com.example.negocio.precio.DescuentoEspecial;
import com.example.negocio.precio.PrecioPaquete;
import com.example.negocio.precio.SolicitudPrecioPaquete;
import com.mycompany.common.dtos.AnotacionBitacoraDTO;
import com.mycompany.common.dtos.ClienteDTO;
import com.mycompany.common.dtos.CotizacionDTO;
import com.mycompany.common.dtos.DatosServicioPaqueteDTO;
import com.mycompany.common.dtos.DetalleCotizacionDTO;
import com.mycompany.common.dtos.MejoraServicioDTO;
import com.mycompany.common.dtos.PaqueteDTO;
import com.mycompany.common.dtos.PaquetePrecioDTO;
import com.mycompany.common.dtos.PaqueteServicioDTO;
import com.mycompany.common.dtos.ServicioDTO;
import com.mycompany.common.util.DescripcionDescuento;
import com.mycompany.persistencia.enums.EstadoCotizacion;
import com.mycompany.persistencia.enums.MetodoPago;
import com.mycompany.persistencia.enums.TipoDescuento;
import com.mycompany.persistencia.enums.TurnoEvento;
import com.mycompany.presentacion.context.CotizacionContext;
import com.mycompany.presentacion.context.FiltroCotizaciones;
import com.mycompany.presentacion.utils.ComboHoras;
import com.mycompany.presentacion.utils.DialogoBitacora;
import com.mycompany.presentacion.utils.DialogoGuardarPdf;
import com.mycompany.presentacion.utils.Espera;
import com.mycompany.presentacion.utils.ModalHelper;
import com.mycompany.presentacion.utils.TablaPreciosPaquete;
import com.mycompany.presentacion.utils.ViewSwitcher;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener; 
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets; 
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.shape.SVGPath;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.StringConverter;
import lombok.RequiredArgsConstructor;
import org.controlsfx.control.SearchableComboBox;
import org.springframework.stereotype.Controller;

import java.awt.Desktop;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Controller
@RequiredArgsConstructor
public class CotizacionController {

    // ─── USE CASES ───────────────────────────────────────────────────────────
    private final BuscarClienteUseCase buscarClienteUseCase;
    private final ConsultarCatalogoUseCase consultarCatalogoUseCase;
    private final VerificarDisponibilidadTurnoUseCase verificarDisponibilidadTurnoUseCase;
    private final CalcularTotalCotizacionUseCase calcularTotalCotizacionUseCase;
    private final CrearCotizacionUseCase crearCotizacionUseCase;
    private final ListarCotizacionesUseCase listarCotizacionesUseCase;  // Fix #3: fuente de verdad para totales
    private final ModificarCotizacionUseCase modificarCotizacionUseCase;
    private final EliminarCotizacionUseCase eliminarCotizacionUseCase;
    private final GenerarComprobanteUseCase generarComprobanteUseCase;
    private final GenerarContratoUseCase generarContratoUseCase;
    private final RegistrarAnticipoUseCase registrarAnticipoUseCase;
    private final CotizacionContext cotizacionContext;
    private final CalcularPrecioPaqueteUseCase calcularPrecioPaqueteUseCase;
    private final BitacoraEventosUseCase bitacoraEventosUseCase;

    // ─── COMPONENTES FXML ─────────────────────────────────────────────────────
    @FXML
    private SearchableComboBox<ClienteDTO> comboClientes;
    // Bitácora privada: aviso de anotaciones del cliente y botón de la del evento.
    @FXML private HBox boxAvisoBitacora;
    @FXML private Label lblAvisoBitacora;
    @FXML private Button btnBitacora;
    /** Cotización abierta, para el botón Bitácora; nula si es nueva. */
    private CotizacionDTO cotizacionBitacora;
    @FXML
    private SearchableComboBox<PaqueteDTO> comboPaquetes;
    @FXML
    private DatePicker datePickerFecha;
    @FXML
    private ComboBox<TurnoEvento> comboTurnos;
    @FXML private ComboBox<LocalTime> comboHoraInicio;
    @FXML private ComboBox<LocalTime> comboHoraFin;
    @FXML
    private TextArea textAreaNotas;

    @FXML private HBox boxOpcionesPaquete;
    @FXML private ComboBox<OpcionComida> comboComida;
    @FXML private ComboBox<Integer> comboPersonas;

    @FXML
    private Label lblNombrePaquete;
    @FXML
    private Label lblPrecioPaquete;
    @FXML
    private Label lblDetallesPaquete;
    // Ticket arriba del total: paquete a precio de lista, extras, descuento y total.
    @FXML private Label lblTicketPaquete;
    @FXML private Label lblTicketPaqueteImporte;
    @FXML private HBox boxTicketDescuento;
    @FXML private Label lblTicketDescuento;
    @FXML private Label lblTicketDescuentoImporte;
    @FXML private HBox boxTicketMejoras;
    @FXML private Label lblTicketMejoras;
    @FXML private HBox boxTicketDescuentoEspecial;
    @FXML private Label lblTicketDescuentoEspecial;
    @FXML private Label lblTicketDescuentoEspecialImporte;
    @FXML private Button btnDescuentoEspecial;
    // Mejoras al paquete (dentro de la tarjeta del paquete).
    @FXML private VBox boxMejoras;
    @FXML private Button btnMejorarServicio;
    @FXML private Label lblSinMejoras;
    @FXML private VBox listaMejoras;
    @FXML private VBox boxHorasPaquete;
    @FXML private Button btnHorasPaquete;
    @FXML private VBox listaHorasPaquete;
    @FXML
    private Label lblTotalEstimado;
    @FXML
    private Label lblErrorTurnos;
    @FXML
    private TextField txtNombreFestejado;
    /** Años que cumple; opcional. */
    @FXML
    private TextField txtEdadFestejado;
    @FXML
    private TextField txtTematica;
    @FXML private VBox panelPagos;
    @FXML private Label lblPagado;
    @FXML private Label lblRestante;
    @FXML private TextField txtAbono;
    
    @FXML private ListView<DetalleCotizacionDTO> listaServiciosExtras;
    @FXML private Label lblSubtotalExtras;

    @FXML private Button btnVolver;
    @FXML private Label lblTituloCotizacion;
    @FXML private Label lblSubtituloCotizacion;
    @FXML private Button btnRegistrarAbono;
    @FXML private Button btnConfirmarEdicion;
    @FXML
    private Button btnEliminarCotizacion;

    @FXML
    private Button btnAnadirServicio;
    @FXML
    private Button btnGuardarBorrador;
    @FXML
    private Button btnConfirmarCotizacion;

    @FXML private ComboBox<MetodoPago> comboMetodoPago;
    @FXML private HBox boxBotonesNuevos;
    @FXML private HBox boxBotonesEdicion;
    @FXML private Button btnGuardarCambios;

    /**
     * Servicios extra de la cotización, como se guardan: un renglón con su cantidad, precio
     * pactado y datos de logística (hora, especificaciones, desglose y ubicación). Los
     * renglones del mismo servicio con los mismos datos se juntan en uno solo.
     */
    private final ObservableList<DetalleCotizacionDTO> extrasSeleccionados = FXCollections.observableArrayList();
    private ListChangeListener<DetalleCotizacionDTO> listenerExtras;

    /** Servicios incluidos del paquete que se cambian por otros, con la diferencia que se cobra. */
    private final List<MejoraServicioDTO> mejorasSeleccionadas = new ArrayList<>();

    /**
     * Hora de llegada y especificaciones de lo que incluye el paquete (y de la comida), por el
     * servicio que incluye el paquete. Se conservan aunque se cambie de paquete: el servidor guarda
     * solo las de servicios que incluya el paquete elegido.
     */
    private final java.util.Map<Long, DatosServicioPaqueteDTO> datosPaquete = new java.util.LinkedHashMap<>();

    /** Descuento especial (puntual) de la cotización; todo nulo si no lleva. */
    private String descuentoEspecialMotivo;
    private TipoDescuento descuentoEspecialTipo;
    private Double descuentoEspecialValor;

    /** La cotización abierta solo se consulta: no se pueden quitar mejoras ni cambiar el descuento. */
    private boolean soloLectura;

    /**
     * Disponibilidad ya consultada, por mes. El calendario pinta unas 42 celdas por
     * mes; consultar cada día por separado eran 84 consultas a la base cada vez que
     * se abría o se cambiaba de mes. Aquí se hace una consulta por mes mostrado.
     */
    private final java.util.Map<java.time.YearMonth, java.util.Map<LocalDate, String>> disponibilidadPorMes =
        new java.util.HashMap<>();

    /** "LIBRE", "AMARILLO" (un turno ocupado) o "GRIS" (día lleno). */
    private String estadoDelDia(LocalDate fecha) {
        java.time.YearMonth mes = java.time.YearMonth.from(fecha);
        return disponibilidadPorMes
            .computeIfAbsent(mes, m -> verificarDisponibilidadTurnoUseCase
                .obtenerEstadosDisponibilidad(m.atDay(1), m.atEndOfMonth()))
            .getOrDefault(fecha, "LIBRE");
    }

    /** Comida que ofrece el paquete elegido. */
    public record OpcionComida(Long id, String nombre) {
        @Override
        public String toString() {
            return nombre;
        }
    }

    /**
     * Paquete, comida y personas de la cotización abierta, como están guardados. Con esa
     * selección el precio lo pide al caso de uso aunque falte elegir comida o personas
     * (p. ej. si el paquete cambió de precio fijo a tabla), para mostrar el pactado.
     * {@code incluidosVendidos}: lo que incluía el paquete al venderse (null si no tiene copia).
     */
    private record SeleccionGuardada(Long paqueteId, Long comidaId, Integer personas, String descripcionVendida,
                                     List<PaqueteServicioDTO> incluidosVendidos) {
        boolean coincide(Long paqueteId, Long comidaId, Integer personas) {
            return java.util.Objects.equals(this.paqueteId, paqueteId)
                && java.util.Objects.equals(this.comidaId, comidaId)
                && java.util.Objects.equals(this.personas, personas);
        }
    }

    /**
     * Precio del paquete con la selección actual (de lista, descuento y final);
     * {@code null} si falta elegir algo o no es válida.
     */
    private PrecioPaquete precioActual;
    private SeleccionGuardada seleccionGuardada;
    /** Mientras se llenan los combos por código no se recalcula en cada cambio. */
    private boolean aplicandoPaquete;

    private boolean isModoEdicion()              { return cotizacionContext.isModoEdicion(); }
    private Long getCotizacionEnEdicionId()       { return cotizacionContext.getCotizacionEnEdicionId(); }
    private EstadoCotizacion getEstadoEdicion()   { return cotizacionContext.getEstadoEdicionActual(); }
    private LocalDate getFechaEdicion()           { return cotizacionContext.getFechaEdicionActual(); }
    private TurnoEvento getTurnoEdicion()         { return cotizacionContext.getTurnoEdicionActual(); }

    private void cambiarModoInterfaz(boolean edicion) {
        if (boxBotonesNuevos != null) {
            boxBotonesNuevos.setVisible(!edicion);
            boxBotonesNuevos.setManaged(!edicion);
        }
        if (boxBotonesEdicion != null) {
            boxBotonesEdicion.setVisible(edicion);
            boxBotonesEdicion.setManaged(edicion);
        }
    }
    
    @FXML
    private void guardarCambios() {
        EstadoCotizacion estado = getEstadoEdicion();
        if (estado == null) estado = EstadoCotizacion.BORRADOR;

        CotizacionDTO r = guardarOActualizarCotizacion(estado);
        if (r != null) {
            Alert ok = new Alert(Alert.AlertType.INFORMATION, "Cambios guardados exitosamente.");
            ok.showAndWait();
            volverAlListado(FiltroCotizaciones.de(r.getEstado(), r.getFecha()));
        }
    }
    @FXML
    public void initialize() {
        if (comboMetodoPago != null) {
            comboMetodoPago.getItems().setAll(MetodoPago.values());
            comboMetodoPago.setValue(MetodoPago.EFECTIVO);
        }

        if (txtAbono != null) {
            txtAbono.setTextFormatter(new javafx.scene.control.TextFormatter<>(change -> {
                if (change.getControlNewText().matches("\\d*(\\.\\d*)?")) return change;
                return null;
            }));
        }
        
        precioActual = null;
        seleccionGuardada = null;
        aplicandoPaquete = false;
        // El controlador se reutiliza entre aperturas de la pantalla: se limpia lo de la anterior.
        mejorasSeleccionadas.clear();
        datosPaquete.clear();
        descuentoEspecialMotivo = null;
        descuentoEspecialTipo = null;
        descuentoEspecialValor = null;
        soloLectura = false;
        if (btnMejorarServicio != null) btnMejorarServicio.setDisable(false);
        if (btnDescuentoEspecial != null) btnDescuentoEspecial.setDisable(false);

        ComboHoras.configurarInicio(comboHoraInicio);
        ComboHoras.configurarFin(comboHoraFin);
        configurarComboClientes();
        configurarComboPaquetes();
        configurarOpcionesPaquete();
        configurarListaServiciosExtras();

        if (listenerExtras != null) {
            extrasSeleccionados.removeListener(listenerExtras);
        }
        listenerExtras = c -> {
            if (lblSubtotalExtras != null) {
                lblSubtotalExtras.setText(String.format("$%,.2f", ExtrasCotizacion.subtotal(extrasSeleccionados)));
            }
        };
        extrasSeleccionados.addListener(listenerExtras);

        extrasSeleccionados.clear();
        
        cambiarModoInterfaz(false);

        boolean catalogoDisponible = true;
        try {
            configurarListaServiciosExtras();
        } catch (Exception ex) {
            catalogoDisponible = false;
            mostrarError("No fue posible obtener el catálogo de servicios/paquetes. El flujo se cancela.");
            deshabilitarFlujoPorCatalogo();
        }

        LocalDate fechaSeleccionada = cotizacionContext.getFechaSeleccionada();
        if (fechaSeleccionada != null && datePickerFecha != null) {
            datePickerFecha.setValue(fechaSeleccionada);
            configurarComboTurnos(fechaSeleccionada);
        } else if (comboTurnos != null) {
            comboTurnos.setDisable(true);
        }

        if (datePickerFecha != null) {
            // Bloquear escritura manual
            datePickerFecha.setEditable(false);

            // Cada vez que se abre el calendario se vuelve a consultar la disponibilidad.
            disponibilidadPorMes.clear();
            datePickerFecha.setOnShowing(e -> disponibilidadPorMes.clear());

            datePickerFecha.setDayCellFactory(picker -> new DateCell() {
                @Override
                public void updateItem(LocalDate date, boolean empty) {
                    super.updateItem(date, empty);
                    if (date != null) {
                        // Si se está editando, permitimos seleccionar la fecha actual aunque no haya turnos
                        if (isModoEdicion() && getFechaEdicion() != null && date.equals(getFechaEdicion())) {
                            setDisable(false);
                            return;
                        }

                        if (date.isBefore(LocalDate.now())) {
                            setDisable(true);
                            setStyle("-fx-background-color: #f2f2f2; -fx-text-fill: #b2b2b2;");
                        } else {
                            // Lógica de colores según Flujo 2.2.1 y 2.2.2
                            String estado = estadoDelDia(date);
                            if (estado.equals("GRIS")) {
                                setDisable(true);
                                setStyle("-fx-background-color: #bdc3c7;"); // Gris (Bloqueado)
                            } else if (estado.equals("AMARILLO")) {
                                setStyle("-fx-background-color: #f1c40f;"); // Amarillo (Parcial)
                            }
                        }
                    }
                }
            });

            datePickerFecha.valueProperty().addListener((observable, oldValue, newValue) -> {
                if (newValue != null) {
                    configurarComboTurnos(newValue);
                } else {
                    comboTurnos.setDisable(true);
                    comboTurnos.getItems().clear();
                    ocultarErrorTurnos();
                }
                validarFormularioCompleto();
            });
        }

        cotizacionBitacora = null;
        comboClientes.valueProperty().addListener((obs, old, val) -> {
            validarFormularioCompleto();
            actualizarAvisoBitacora();
        });
        comboPaquetes.valueProperty().addListener((obs, old, val) -> validarFormularioCompleto());
        // La fecha se manda al cálculo del precio (para los descuentos que vengan después).
        if (datePickerFecha != null) {
            datePickerFecha.valueProperty().addListener((obs, old, val) -> actualizarPrecioPaquete());
        }
        comboTurnos.valueProperty().addListener((obs, old, val) -> validarFormularioCompleto());
        // La comida también lleva su hora de llegada.
        if (comboComida != null) comboComida.valueProperty().addListener((obs, old, val) -> refrescarHorasPaquete());
        comboHoraInicio.valueProperty().addListener((obs, old, val) -> validarFormularioCompleto());
        comboHoraFin.valueProperty().addListener((obs, old, val) -> validarFormularioCompleto());
        if (txtNombreFestejado != null) txtNombreFestejado.textProperty().addListener((obs, old, val) -> validarFormularioCompleto());
        if (txtEdadFestejado != null) {
            // Solo números, hasta 3 cifras (el máximo lo revisa el caso de uso).
            txtEdadFestejado.setTextFormatter(new TextFormatter<String>(cambio ->
                    cambio.getControlNewText().matches("\\d{0,3}") ? cambio : null));
        }
        if (txtTematica != null) txtTematica.textProperty().addListener((obs, old, val) -> validarFormularioCompleto());

        actualizarTotalEstimado();
        validarFormularioCompleto();
        btnEliminarCotizacion.setDisable(true);
        if (!catalogoDisponible) {
            // Garantizamos cancelación del flujo 2.2.8
            btnAnadirServicio.setDisable(true);
            btnGuardarBorrador.setDisable(true);
            btnConfirmarCotizacion.setDisable(true);
        }

        // Se llegó desde Cotizaciones, Eventos o Inicio para abrir una ya guardada.
        if (isModoEdicion() && getCotizacionEnEdicionId() != null) {
            abrirCotizacionGuardada(getCotizacionEnEdicionId());
        }
    }

    // ─── GUARDAR/ACTUALIZAR COTIZACIÓN ──────────────────────────────────────
    @FXML
    private void guardarBorrador() {
        CotizacionDTO r = guardarOActualizarCotizacion(EstadoCotizacion.BORRADOR);
        if(r != null) {
            Alert ok = new Alert(Alert.AlertType.INFORMATION, "Borrador guardado. Folio: " + r.getFolio());
            ok.showAndWait();
            volverAlListado(FiltroCotizaciones.de(r.getEstado(), r.getFecha()));
        }
    }

    @FXML
    private void confirmarCotizacion() {
        // Fix #7: leer estado desde contexto
        CotizacionDTO r;
        if (!isModoEdicion()) {
            r = guardarOActualizarCotizacion(EstadoCotizacion.BORRADOR);
        } else {
            EstadoCotizacion estado = getEstadoEdicion();
            r = guardarOActualizarCotizacion(estado != null ? estado : EstadoCotizacion.BORRADOR);
        }

        if (r == null) return;

        double pagado = registrarAnticipoUseCase.obtenerTotalAbonado(getCotizacionEnEdicionId());
        // Anticipo que confirma la cotización: $3,000, o el total si vale menos.
        double minimo = registrarAnticipoUseCase.obtenerAnticipoMinimo(getCotizacionEnEdicionId());
        if (pagado >= minimo) {
            guardarOActualizarCotizacion(EstadoCotizacion.VIGENTE);
            Alert ok = new Alert(Alert.AlertType.INFORMATION, "Cotización confirmada y evento creado (Fechas bloqueadas).");
            ok.showAndWait();
            volverAlListado(FiltroCotizaciones.CONFIRMADAS);
        } else {
            pedirMontoAnticipo(minimo, minimo - pagado).ifPresent(montoStr -> {
                try {
                    double monto = Double.parseDouble(montoStr.replace("$", "").replace(",", "").trim());
                    if (pagado + monto < minimo) {
                        mostrarError(String.format("El pago total no alcanza el anticipo mínimo de $%,.2f.", minimo));
                        return;
                    }
                    MetodoPago metodo = pedirMetodoPago();
                    if (metodo == null) {
                        return; // se canceló la selección del método de pago
                    }
                    registrarAnticipoUseCase.registrarAnticipo(getCotizacionEnEdicionId(), monto, metodo);
                    guardarOActualizarCotizacion(EstadoCotizacion.VIGENTE);
                    actualizarPagosUI();
                    imprimirComprobante(getCotizacionEnEdicionId());

                    Alert ok = new Alert(Alert.AlertType.INFORMATION, "Cotización confirmada y evento creado exitosamente.");
                    ok.showAndWait();
                    volverAlListado(FiltroCotizaciones.CONFIRMADAS);
                } catch(NumberFormatException e) {
                    mostrarError("Monto inválido.");
                } catch(Exception e) {
                    mostrarError(e.getMessage());
                }
            });
            // Si no se completó el pago, la cotización ya quedó guardada: se muestra como tal.
            if (isModoEdicion() && getCotizacionEnEdicionId() != null) {
                abrirCotizacionGuardada(getCotizacionEnEdicionId());
            }
        }
    }

    private CotizacionDTO guardarOActualizarCotizacion(EstadoCotizacion estadoObjetivo) {
        try {
            CotizacionDTO dto = construirDtoCotizacionDesdeFormulario(estadoObjetivo);
            CotizacionDTO resultado;
            if (isModoEdicion()) {  // Fix #7: leer desde contexto
                resultado = modificarCotizacionUseCase.modificarCotizacion(getCotizacionEnEdicionId(), dto);
            } else {
                resultado = crearCotizacionUseCase.crearCotizacion(dto);
                // Fix #7: escribir al contexto en lugar de campos locales
                cotizacionContext.setModoEdicion(true);
                cotizacionContext.setCotizacionEnEdicionId(resultado.getId());
                cotizacionContext.setFechaEdicionActual(resultado.getFecha());
                cotizacionContext.setTurnoEdicionActual(resultado.getTurno());
                cotizacionContext.setEstadoEdicionActual(resultado.getEstado());
            }
            return resultado;
        } catch (CotizacionException ex) {
            mostrarError(ex.getMessage());
            return null;
        } catch (Exception ex) {
            mostrarError("Error inesperado al guardar la cotización.");
            ex.printStackTrace();
            return null;
        }
    }

    // ─── ALERTAS ─────────────────────────────────────────────────────────────
    private void mostrarModalCotizacionGuardada(CotizacionDTO cotizacionGuardada) {
        if (cotizacionGuardada == null) return;

        Stage modalStage = new Stage();
        modalStage.setTitle("Cotización Guardada");
        modalStage.initModality(Modality.APPLICATION_MODAL);
        modalStage.initStyle(StageStyle.UTILITY);
        modalStage.setResizable(false);

        String folio = cotizacionGuardada.getFolio() != null ? cotizacionGuardada.getFolio() : "-";

        VBox root = new VBox();
        root.setStyle("-fx-background-color: white; -fx-background-radius: 10; -fx-padding: 0;");

        VBox header = new VBox();
        header.setStyle("-fx-background-color: #2ecc71; -fx-padding: 16 22 12 22; -fx-background-radius: 10 10 0 0;");

        HBox headerTop = new HBox();
        headerTop.setAlignment(Pos.CENTER_LEFT);

        SVGPath checkIcon = new SVGPath();
        // Check simple
        checkIcon.setContent("M9 11.5L4.5 7l-1.5 1.5L9 14.5 21 2.5 19.5 1 9 11.5Z");
        checkIcon.setFill(javafx.scene.paint.Color.WHITE);
        checkIcon.setScaleX(1.2);
        checkIcon.setScaleY(1.2);
        headerTop.getChildren().add(checkIcon);

        Label title = new Label("¡Cotización Guardada!");
        title.setStyle("-fx-text-fill: white; -fx-font-size: 18px; -fx-font-weight: bold;");

        Label subtitle = new Label("Folio generado: " + folio);
        subtitle.setStyle("-fx-text-fill: white; -fx-font-size: 11px;");

        VBox headerText = new VBox(title, subtitle);
        headerText.setAlignment(Pos.CENTER_LEFT);
        headerText.setSpacing(4);

        header.getChildren().addAll(headerTop, headerText);

        // Body
        VBox body = new VBox();
        body.setStyle("-fx-padding: 16 22 18 22;");
        body.setSpacing(12);

        Label q = new Label("¿Desea registrar anticipo ahora?");
        q.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");

        Label req = new Label("Requerido para hacer el pago final.");
        req.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 11px;");

        TextField txtAnticipo = new TextField("0.00");
        txtAnticipo.setPrefWidth(120);
        txtAnticipo.setStyle("-fx-text-fill: #2c3e50;");
        txtAnticipo.setPromptText("0.00");

        Button btnRegistrarPago = new Button("Registrar Pago");
        btnRegistrarPago.getStyleClass().add("boton-azul");
        btnRegistrarPago.setOnAction(ev -> {
            try {
                if (cotizacionGuardada.getId() == null) {
                    mostrarError("No se encontró el ID de la cotización para registrar el pago.");
                    return;
                }
                String raw = txtAnticipo.getText();
                if (raw == null || raw.trim().isEmpty()) raw = "0";
                raw = raw.replace("$", "").replace(",", "").trim();

                double anticipo = Double.parseDouble(raw);
                registrarAnticipoUseCase.registrarAnticipo(cotizacionGuardada.getId(), anticipo, MetodoPago.EFECTIVO);

                Alert ok = new Alert(Alert.AlertType.INFORMATION);
                ok.setTitle("Pago registrado");
                ok.setHeaderText(null);
                ok.setContentText("Anticipo registrado exitosamente.");
                ok.showAndWait();
            } catch (CotizacionException ex) {
                mostrarError(ex.getMessage());
            } catch (Exception ex) {
                mostrarError("No se pudo registrar el anticipo. Intente de nuevo.");
            }
        });

        HBox anticipoRow = new HBox(12, txtAnticipo, btnRegistrarPago);
        anticipoRow.setAlignment(Pos.CENTER_LEFT);

        // Footer buttons
        Button btnCrearSalir = new Button("Crear y Salir");
        btnCrearSalir.setStyle("-fx-background-color: transparent; -fx-text-fill: #7f8c8d; -fx-font-weight: bold;");
        btnCrearSalir.setOnAction(ev -> modalStage.close());

        Button btnImprimir = new Button("Imprimir Comprobante");
        btnImprimir.getStyleClass().add("boton-azul-claro");
        btnImprimir.setOnAction(ev -> {
            if (cotizacionGuardada.getId() == null) {
                mostrarError("No se encontró el ID de la cotización para imprimir.");
                return;
            }
            File destino = DialogoGuardarPdf.elegir(modalStage, "Guardar comprobante PDF",
                    generarComprobanteUseCase.nombreArchivo(cotizacionGuardada.getId()));
            if (destino == null) return;

            try {
                byte[] pdf = generarComprobanteUseCase.generarComprobante(cotizacionGuardada.getId());
                try (FileOutputStream fos = new FileOutputStream(destino)) {
                    fos.write(pdf);
                }

                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(destino);
                }
            } catch (Exception ex) {
                mostrarError("No se pudo generar el comprobante. Intente de nuevo.");
            }
        });

        Button btnContrato = new Button("Generar Contrato");
        btnContrato.getStyleClass().add("boton-azul-claro");
        btnContrato.setOnAction(ev -> {
            if (cotizacionGuardada.getId() == null) {
                mostrarError("No se encontró el ID de la cotización para imprimir.");
                return;
            }
            File destino = DialogoGuardarPdf.elegir(modalStage, "Guardar contrato PDF",
                    generarContratoUseCase.nombreArchivo(cotizacionGuardada.getId()));
            if (destino == null) return;

            try {
                byte[] pdf = generarContratoUseCase.generarContrato(cotizacionGuardada.getId());
                try (FileOutputStream fos = new FileOutputStream(destino)) {
                    fos.write(pdf);
                }

                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(destino);
                }
            } catch (Exception ex) {
                mostrarError("No se pudo generar el contrato. Intente de nuevo.");
            }
        });

        HBox footer = new HBox(18, btnCrearSalir, btnImprimir, btnContrato);
        footer.setAlignment(Pos.CENTER_RIGHT);

        body.getChildren().addAll(q, req, anticipoRow, footer);

        root.getChildren().addAll(header, body);
        modalStage.setScene(new Scene(root));
        modalStage.showAndWait();
    }

    private void mostrarError(String mensaje) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Error");
        alert.setHeaderText("Revisa los datos ingresados");
        alert.setContentText(mensaje);
        alert.showAndWait();
    }

    // ─── CANCELAR FLUJO POR CATÁLOGO (Flujo 2.2.8) ──────────────────────────
    private void deshabilitarFlujoPorCatalogo() {
        if (comboPaquetes != null) comboPaquetes.setDisable(true);
        if (comboComida != null) comboComida.setDisable(true);
        if (comboPersonas != null) comboPersonas.setDisable(true);
        if (listaServiciosExtras != null) listaServiciosExtras.setDisable(true);
        if (btnAnadirServicio != null) btnAnadirServicio.setDisable(true);
        if (btnMejorarServicio != null) btnMejorarServicio.setDisable(true);
        if (btnDescuentoEspecial != null) btnDescuentoEspecial.setDisable(true);
        if (btnGuardarBorrador != null) btnGuardarBorrador.setDisable(true);
        if (btnConfirmarCotizacion != null) btnConfirmarCotizacion.setDisable(true);
    }

    // ─── CARGAR COTIZACIÓN EN FORMULARIO (Flujo 2.2.6) ─────────────────────
    private void cargarCotizacionEnFormulario(CotizacionDTO cotizacion) {
        if (cotizacion == null) return;
        // Las mejoras se cargan al final; mientras se elige el paquete por código no hay que revisarlas.
        mejorasSeleccionadas.clear();

        if (cotizacion.getFecha() != null && datePickerFecha != null) {
            datePickerFecha.setValue(cotizacion.getFecha());
            configurarComboTurnos(cotizacion.getFecha());
        }

        if (cotizacion.getClienteId() != null) {
            ClienteDTO clienteEncontrado = comboClientes.getItems().stream()
                .filter(c -> c.getId() != null && c.getId().equals(cotizacion.getClienteId()))
                .findFirst()
                .orElse(null);
            comboClientes.setValue(clienteEncontrado);
        }

        if (cotizacion.getPaqueteId() != null) {
            // El precio pactado se respeta mientras no se cambie el paquete, la comida, las personas
            // o la fecha; lo decide CalcularPrecioPaqueteUseCase comparando con lo guardado.
            seleccionGuardada = new SeleccionGuardada(cotizacion.getPaqueteId(), cotizacion.getComidaId(),
                cotizacion.getPersonas(), cotizacion.getPaqueteDescripcion(), cotizacion.getServiciosIncluidos());
            PaqueteDTO paqueteEncontrado = comboPaquetes.getItems().stream()
                .filter(p -> p.getId() != null && p.getId().equals(cotizacion.getPaqueteId()))
                .findFirst()
                .orElse(null);
            if (paqueteEncontrado == null) {
                // Paquete dado de baja después de cotizar: se agrega para que la cotización
                // se vea completa y se pueda seguir editando con su precio pactado.
                paqueteEncontrado = consultarCatalogoUseCase.obtenerPaquetePorId(cotizacion.getPaqueteId());
                if (paqueteEncontrado != null) {
                    comboPaquetes.getItems().add(paqueteEncontrado);
                }
            }
            comboPaquetes.setValue(paqueteEncontrado);
            aplicarPaquete(paqueteEncontrado, cotizacion.getComidaId(), cotizacion.getComidaNombre(), cotizacion.getPersonas());
        }

        if (cotizacion.getTurno() != null) {
            comboTurnos.setValue(cotizacion.getTurno());
        }
        // Las cotizaciones guardadas antes de capturar el horario llegan sin horas: se piden al guardar.
        comboHoraInicio.setValue(cotizacion.getHoraInicio());
        comboHoraFin.setValue(cotizacion.getHoraFin());

        textAreaNotas.setText(cotizacion.getNotas() != null ? cotizacion.getNotas() : "");
        txtNombreFestejado.setText(cotizacion.getNombreFestejado() != null ? cotizacion.getNombreFestejado() : "");
        txtEdadFestejado.setText(cotizacion.getEdadFestejado() != null ? String.valueOf(cotizacion.getEdadFestejado()) : "");
        txtTematica.setText(cotizacion.getTematica() != null ? cotizacion.getTematica() : "");

        // Seleccionamos los extras previamente guardados y los metemos a la lista visual
        if (listaServiciosExtras != null) {
            // Los extras se reconstruyen desde lo GUARDADO en la cotización (nombre,
            // precio pactado y datos de logística), no desde el catálogo actual: así
            // editar no cambia el precio si el servicio subió después, ni pierde los
            // extras cuyo servicio fue desactivado. Las cotizaciones viejas traen un
            // renglón por unidad: se juntan y al guardar quedan como uno con su cantidad.
            extrasSeleccionados.setAll(ExtrasCotizacion.juntarIguales(cotizacion.getDetalles()));
        }

        // Mejoras y descuento especial como se guardaron.
        mejorasSeleccionadas.clear();
        if (cotizacion.getMejoras() != null) {
            mejorasSeleccionadas.addAll(cotizacion.getMejoras());
        }
        datosPaquete.clear();
        if (cotizacion.getDatosPaquete() != null) {
            for (DatosServicioPaqueteDTO d : cotizacion.getDatosPaquete()) {
                if (d != null && d.getServicioId() != null) datosPaquete.put(d.getServicioId(), d);
            }
        }
        descuentoEspecialMotivo = cotizacion.getDescuentoEspecialMotivo();
        descuentoEspecialTipo = cotizacion.getDescuentoEspecialTipo();
        descuentoEspecialValor = cotizacion.getDescuentoEspecialValor();
        refrescarMejoras();

        actualizarTotalEstimado();
        actualizarPagosUI();
    }

    // ─── ABRIR COTIZACIÓN GUARDADA / SALIR ─────────────────────────────────
    private void abrirCotizacionGuardada(Long id) {
        CotizacionDTO cotizacion = listarCotizacionesUseCase.obtenerPorId(id);
        if (cotizacion == null || cotizacion.getEstado() == EstadoCotizacion.ELIMINADA) {
            mostrarError("Esta cotización ya no existe.");
            // Después de terminar de cargar esta pantalla, para no pisar la navegación.
            Platform.runLater(() -> volverAlListado(FiltroCotizaciones.POR_CONFIRMAR));
            return;
        }
        cotizacionContext.setFechaEdicionActual(cotizacion.getFecha());
        cotizacionContext.setTurnoEdicionActual(cotizacion.getTurno());
        cotizacionContext.setEstadoEdicionActual(cotizacion.getEstado());

        cargarCotizacionEnFormulario(cotizacion);
        cambiarModoInterfaz(true);

        boolean esBorrador = cotizacion.getEstado() == EstadoCotizacion.BORRADOR;
        boolean esVigenteFutura = cotizacion.getEstado() == EstadoCotizacion.VIGENTE
                && cotizacion.getFecha() != null && !cotizacion.getFecha().isBefore(LocalDate.now());
        boolean editable = esBorrador || esVigenteFutura;
        btnGuardarCambios.setDisable(!editable);
        setSoloLectura(!editable);
        if (!editable) {
            ocultarErrorTurnos(); // en una cotización de solo consulta no aplica elegir turno
        }
        // Confirmada y el evento es hoy (en curso): ya no se cambia de fecha ni de turno;
        // si no se realiza, se cancela. Lo demás (horario, notas, extras) sí se puede editar.
        if (cotizacion.getEstado() == EstadoCotizacion.VIGENTE && LocalDate.now().equals(cotizacion.getFecha())) {
            datePickerFecha.setDisable(true);
            comboTurnos.setDisable(true);
        }

        lblTituloCotizacion.setText("Cotización " + (cotizacion.getFolio() != null ? cotizacion.getFolio() : ""));
        btnVolver.setText("← Volver sin guardar");
        actualizarAccionesPorEstado(cotizacion);
        cotizacionBitacora = cotizacion;
        mostrarBotonBitacora();
    }

    // ─── BITÁCORA PRIVADA ────────────────────────────────────────────────────

    /** Avisa si el cliente elegido tiene anotaciones en la bitácora de sus otros eventos. */
    private void actualizarAvisoBitacora() {
        if (boxAvisoBitacora == null) return;
        ClienteDTO cliente = comboClientes.getValue();
        long n = 0;
        if (cliente != null) {
            try {
                n = bitacoraEventosUseCase.contarDelCliente(cliente.getId(), cotizacionAbiertaId());
            } catch (Exception ignorado) {
                // Sin el conteo no se muestra el aviso; la cotización sigue normal.
            }
        }
        boolean hay = n > 0;
        if (hay) {
            lblAvisoBitacora.setText("📝 Este cliente tiene " + n
                    + (n == 1 ? " anotación" : " anotaciones") + " en la bitácora de otros eventos");
        }
        boxAvisoBitacora.setVisible(hay);
        boxAvisoBitacora.setManaged(hay);
    }

    @FXML
    private void verBitacoraCliente() {
        ClienteDTO cliente = comboClientes.getValue();
        if (cliente == null) return;
        try {
            DialogoBitacora.abrirDelCliente(comboClientes.getScene().getWindow(), cliente.getNombre(),
                    bitacoraEventosUseCase.delCliente(cliente.getId(), cotizacionAbiertaId()));
        } catch (Exception ex) {
            mostrarError("No se pudo abrir la bitácora del cliente: " + ex.getMessage());
        }
    }

    private void mostrarBotonBitacora() {
        if (btnBitacora == null) return;
        boolean hay = cotizacionBitacora != null && cotizacionBitacora.getId() != null;
        btnBitacora.setVisible(hay);
        btnBitacora.setManaged(hay);
        if (!hay) return;
        long n = 0;
        try {
            n = bitacoraEventosUseCase.contar(cotizacionBitacora.getId());
        } catch (Exception ignorado) {
            // El botón solo dice "Bitácora".
        }
        btnBitacora.setText(n > 0 ? "📝 Bitácora (" + n + ")" : "📝 Bitácora");
    }

    /** Anotaciones privadas de este evento: no salen en el contrato ni en ningún documento. */
    @FXML
    private void abrirBitacora() {
        if (cotizacionBitacora == null) return;
        CotizacionDTO c = cotizacionBitacora;
        DialogoBitacora.abrirDeEvento(btnBitacora.getScene().getWindow(), c.getId(),
                AnotacionBitacoraDTO.describirEvento(c.getNombreFestejado(), c.getNombreCliente(), c.getFecha())
                + " · " + (c.getNombreCliente() != null ? c.getNombreCliente() : ""));
        mostrarBotonBitacora();
    }

    private Long cotizacionAbiertaId() {
        return isModoEdicion() ? getCotizacionEnEdicionId() : null;
    }

    /** Muestra solo lo que se puede hacer con la cotización en su estado actual. */
    private void actualizarAccionesPorEstado(CotizacionDTO cotizacion) {
        EstadoCotizacion estado = cotizacion.getEstado();
        boolean esBorrador = estado == EstadoCotizacion.BORRADOR;
        boolean cancelada = estado == EstadoCotizacion.CANCELADA;
        boolean fechaPasada = cotizacion.getFecha() != null && cotizacion.getFecha().isBefore(LocalDate.now());

        btnEliminarCotizacion.setDisable(!esBorrador);
        btnEliminarCotizacion.setVisible(esBorrador);
        btnEliminarCotizacion.setManaged(esBorrador);
        btnConfirmarEdicion.setVisible(esBorrador);
        btnConfirmarEdicion.setManaged(esBorrador);

        txtAbono.setDisable(cancelada);
        comboMetodoPago.setDisable(cancelada);
        btnRegistrarAbono.setDisable(cancelada);

        String mensaje;
        if (cancelada) {
            mensaje = "Cancelada. Solo se puede consultar.";
        } else if (esBorrador) {
            mensaje = fechaPasada
                    ? "La fecha ya pasó. Elige otra fecha para poder confirmarla."
                    : "Sin confirmar. Registra el anticipo para apartar la fecha.";
        } else {
            mensaje = fechaPasada
                    ? "Este evento ya pasó. Se puede consultar y registrar pagos."
                    : "Confirmada. Aquí puedes registrar pagos y generar el contrato.";
        }
        lblSubtituloCotizacion.setText(mensaje);
    }

    @FXML
    private void volver() {
        if (isModoEdicion()) {
            volverAlListado(FiltroCotizaciones.de(getEstadoEdicion(), getFechaEdicion()));
            return;
        }
        if (hayDatosCapturados()) {
            ButtonType salir = new ButtonType("Sí, salir", ButtonBar.ButtonData.OK_DONE);
            ButtonType seguir = new ButtonType("Seguir capturando", ButtonBar.ButtonData.CANCEL_CLOSE);
            Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION, "", salir, seguir);
            confirmar.setTitle("Salir de la cotización");
            confirmar.setHeaderText("¿Salir sin guardar?");
            confirmar.setContentText("Se perderá lo que capturaste en esta cotización.");
            if (confirmar.showAndWait().orElse(seguir) != salir) {
                return;
            }
        }
        cotizacionContext.limpiar();
        ViewSwitcher.cargarVista("SeleccionarFecha.fxml");
    }

    private boolean hayDatosCapturados() {
        return comboClientes.getValue() != null || comboPaquetes.getValue() != null
                || comboHoraInicio.getValue() != null || comboHoraFin.getValue() != null
                || !extrasSeleccionados.isEmpty() || !mejorasSeleccionadas.isEmpty() || descuentoEspecialTipo != null
                || !textoVacio(txtNombreFestejado.getText()) || !textoVacio(txtEdadFestejado.getText())
                || !textoVacio(txtTematica.getText())
                || !textoVacio(textAreaNotas.getText());
    }

    private static boolean textoVacio(String texto) {
        return texto == null || texto.isBlank();
    }

    /** Sale de la cotización hacia donde se vino; si es nueva, a la lista de Cotizaciones. */
    private void volverAlListado(FiltroCotizaciones filtro) {
        String regreso = cotizacionContext.getVistaRegreso();
        cotizacionContext.limpiar();
        if (regreso != null && !regreso.equals("Cotizaciones.fxml")) {
            ViewSwitcher.cargarVista(regreso);
            return;
        }
        cotizacionContext.setFiltroLista(filtro);
        ViewSwitcher.cargarVista("Cotizaciones.fxml");
    }

    private void setSoloLectura(boolean soloLectura) {
        if (comboClientes != null) comboClientes.setDisable(soloLectura);
        if (comboPaquetes != null) comboPaquetes.setDisable(soloLectura);
        if (comboComida != null) comboComida.setDisable(soloLectura);
        if (comboPersonas != null) comboPersonas.setDisable(soloLectura);
        if (datePickerFecha != null) datePickerFecha.setDisable(soloLectura);
        if (comboTurnos != null) {
            comboTurnos.setDisable(soloLectura);
            // Si sale de solo lectura pero no hay fecha, debe seguir deshabilitado
            if (!soloLectura && datePickerFecha != null && datePickerFecha.getValue() == null) {
                comboTurnos.setDisable(true);
            }
        }
        if (comboHoraInicio != null) comboHoraInicio.setDisable(soloLectura);
        if (comboHoraFin != null) comboHoraFin.setDisable(soloLectura);
        if (textAreaNotas != null) textAreaNotas.setDisable(soloLectura);
        if (txtNombreFestejado != null) txtNombreFestejado.setDisable(soloLectura);
        if (txtEdadFestejado != null) txtEdadFestejado.setDisable(soloLectura);
        if (txtTematica != null) txtTematica.setDisable(soloLectura);
        if (btnAnadirServicio != null) btnAnadirServicio.setDisable(soloLectura);
        if (listaServiciosExtras != null) listaServiciosExtras.setDisable(soloLectura);
        this.soloLectura = soloLectura;
        if (btnDescuentoEspecial != null) btnDescuentoEspecial.setDisable(soloLectura);
        refrescarMejoras();
    }

    private void validarFormularioCompleto() {
        boolean incompleto = comboClientes == null || comboClientes.getValue() == null ||
                             comboPaquetes == null || comboPaquetes.getValue() == null ||
                             datePickerFecha == null || datePickerFecha.getValue() == null ||
                             comboTurnos == null || comboTurnos.getValue() == null ||
                             comboHoraInicio == null || comboHoraInicio.getValue() == null ||
                             comboHoraFin == null || comboHoraFin.getValue() == null ||
                             txtNombreFestejado == null || txtNombreFestejado.getText() == null || txtNombreFestejado.getText().trim().isEmpty() ||
                             // La temática es opcional.
                             faltaComidaOPersonas();
                             
        if (!isModoEdicion()) {
            if (btnConfirmarCotizacion != null) btnConfirmarCotizacion.setDisable(incompleto);
            if (btnGuardarBorrador != null) btnGuardarBorrador.setDisable(incompleto);
        }
    }

    // ─── ELIMINAR COTIZACIÓN (Flujo 2.2.7) ────────────────────────────────
    @FXML
    private void eliminarCotizacion() {
        if (!isModoEdicion() || getCotizacionEnEdicionId() == null) {  // Fix #7
            mostrarError("Seleccione una cotización para eliminar.");
            return;
        }

        // El folio es el de la cotización EN EDICIÓN (la que se va a eliminar), no el de
        // la fila seleccionada en la lista, que puede ser otra.
        String folio = "";
        try {
            CotizacionDTO enEdicion = listarCotizacionesUseCase.obtenerPorId(getCotizacionEnEdicionId());
            if (enEdicion != null && enEdicion.getFolio() != null) {
                folio = enEdicion.getFolio();
            }
        } catch (RuntimeException ex) {
            // Sin folio la confirmación sigue siendo válida.
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Eliminar cotización");
        confirm.setHeaderText("Confirmar eliminación");
        confirm.setContentText("¿Está seguro de eliminar/desactivar la cotización " + folio + "?");

        ButtonType eliminarBtn = new ButtonType("Eliminar", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelarBtn = ButtonType.CANCEL;
        confirm.getButtonTypes().setAll(eliminarBtn, cancelarBtn);

        var result = confirm.showAndWait();
        if (result.isPresent() && result.get() == eliminarBtn) {
            try {
                eliminarCotizacionUseCase.eliminarCotizacion(getCotizacionEnEdicionId());  // Fix #7
                Alert ok = new Alert(Alert.AlertType.INFORMATION, "Cotización eliminada correctamente.");
                ok.showAndWait();

                volverAlListado(FiltroCotizaciones.POR_CONFIRMAR);
            } catch (CotizacionException ex) {
                mostrarError(ex.getMessage());
            } catch (Exception ex) {
                mostrarError("No se pudo eliminar la cotización. Intente de nuevo.");
            }
        }
    }

    // ─── Construir DTO desde el formulario ───────────────────────────────
    private CotizacionDTO construirDtoCotizacionDesdeFormulario(EstadoCotizacion estadoObjetivo) {
        ClienteDTO clienteSeleccionado = comboClientes.getValue();
        PaqueteDTO paqueteSeleccionado = comboPaquetes.getValue();
        LocalDate fecha = datePickerFecha.getValue();
        TurnoEvento turno = comboTurnos.getValue();

        if (clienteSeleccionado == null) {
            throw new CotizacionException("Debe seleccionar un cliente.");
        }
        if (paqueteSeleccionado == null) {
            throw new CotizacionException("Debe seleccionar un paquete base.");
        }
        if (faltaComidaOPersonas()) {
            throw new CotizacionException("Elija la comida y el número de personas del paquete.");
        }
        if (fecha == null) {
            throw new CotizacionException("Debe seleccionar una fecha para el evento.");
        }
        if (turno == null) {
            throw new CotizacionException("Debe seleccionar un turno (Matutino o Vespertino).");
        }
        LocalTime horaInicio = comboHoraInicio.getValue();
        LocalTime horaFin = comboHoraFin.getValue();
        HorarioEvento.validar(horaInicio, horaFin);

        String notas = textAreaNotas.getText();
        String nombreFestejado = txtNombreFestejado.getText();
        String tematica = txtTematica.getText();

        CotizacionDTO dto = new CotizacionDTO();
        // Usuario con la sesión abierta: queda registrado como quien elaboró la cotización.
        var sesion = ViewSwitcher.getSpringContext().getBean(com.mycompany.presentacion.context.SesionContext.class);
        if (sesion.getUsuarioAutenticado() != null) {
            dto.setUsuarioId(sesion.getUsuarioAutenticado().getId());
        }
        dto.setClienteId(clienteSeleccionado.getId());
        dto.setPaqueteId(paqueteSeleccionado.getId());
        // El precio no se manda: el servidor lo calcula con el paquete, la comida y las personas.
        if (paqueteSeleccionado.isTablaPrecios()) {
            dto.setComidaId(comboComida.getValue().id());
            dto.setPersonas(comboPersonas.getValue());
        }
        dto.setFecha(fecha);
        dto.setTurno(turno);
        dto.setHoraInicio(horaInicio);
        dto.setHoraFin(horaFin);
        dto.setNotas(notas != null && !notas.isBlank() ? notas.trim() : null);
        dto.setNombreFestejado(nombreFestejado != null && !nombreFestejado.isBlank() ? nombreFestejado.trim() : null);
        String edad = txtEdadFestejado.getText();
        dto.setEdadFestejado(edad != null && !edad.isBlank() ? Integer.valueOf(edad.trim()) : null);
        dto.setTematica(tematica != null && !tematica.isBlank() ? tematica.trim() : null);
        dto.setEstado(estadoObjetivo);

        // Servicios extra: cada renglón ya trae su cantidad, precio y datos de logística.
        dto.setDetalles(ExtrasCotizacion.juntarIguales(extrasSeleccionados));
        // Mejoras al paquete y descuento especial: el servidor los revisa y calcula el total.
        dto.setMejoras(new ArrayList<>(mejorasSeleccionadas));
        // Hora y especificaciones de lo que incluye el paquete (el servidor ignora las de otros servicios).
        dto.setDatosPaquete(new ArrayList<>(datosPaquete.values()));
        dto.setDescuentoEspecialMotivo(descuentoEspecialMotivo);
        dto.setDescuentoEspecialTipo(descuentoEspecialTipo);
        dto.setDescuentoEspecialValor(descuentoEspecialValor);

        return dto;
    }

    // ─── CONFIGURACIÓN COMBO TURNOS ───────────────────────────────────────────
    private void configurarComboTurnos(LocalDate fecha) {
        ObservableList<TurnoEvento> turnosDisponibles = FXCollections.observableArrayList();

        if (fecha != null && !fecha.isBefore(LocalDate.now())) {
            for (TurnoEvento turno : TurnoEvento.values()) {
                boolean incluirTurnoEnEdicion = isModoEdicion()
                    && getFechaEdicion() != null
                    && getFechaEdicion().equals(fecha)
                    && getTurnoEdicion() != null
                    && getTurnoEdicion().equals(turno);

                if (incluirTurnoEnEdicion || verificarDisponibilidadTurnoUseCase.esTurnoDisponible(fecha, turno)) {
                    turnosDisponibles.add(turno);
                }
            }
        }

        comboTurnos.setItems(turnosDisponibles);

        if (turnosDisponibles.isEmpty()) {
            comboTurnos.setValue(null);
            comboTurnos.setPromptText("No hay turnos disponibles");
            comboTurnos.setDisable(true);
            mostrarErrorTurnos();
        } else {
            comboTurnos.setPromptText("Seleccione un turno...");
            comboTurnos.setDisable(false);
            ocultarErrorTurnos();
            
            String estado = verificarDisponibilidadTurnoUseCase.obtenerEstadoDisponibilidad(fecha);
            if (estado.equals("AMARILLO")) {
                comboTurnos.setPromptText("Día Parcial: Seleccione un turno libre");
            }
        }

        comboTurnos.setConverter(new StringConverter<TurnoEvento>() {
            @Override
            public String toString(TurnoEvento turno) {
                if (turno == null) return "";
                String nombre = turno.name();
                return nombre.substring(0, 1).toUpperCase() + nombre.substring(1).toLowerCase();
            }
            @Override
            public TurnoEvento fromString(String string) { return null; }
        });
    }

    private void mostrarErrorTurnos() {
        if (lblErrorTurnos != null) {
            lblErrorTurnos.setVisible(true);
            lblErrorTurnos.setManaged(true);
        }
        if (datePickerFecha != null) {
            datePickerFecha.setStyle("-fx-border-color: #e74c3c; -fx-border-width: 2px; -fx-border-radius: 4px;");
        }
    }

    private void ocultarErrorTurnos() {
        if (lblErrorTurnos != null) {
            lblErrorTurnos.setVisible(false);
            lblErrorTurnos.setManaged(false);
        }
        if (datePickerFecha != null) {
            datePickerFecha.setStyle("");
        }
    }

    // ─── CONFIGURACIÓN COMBO CLIENTES ─────────────────────────────────────────
    private void configurarComboClientes() {
        List<ClienteDTO> clienteDTOS = buscarClienteUseCase.obtenerTodos();
        ObservableList<ClienteDTO> listaClientes = FXCollections.observableArrayList(clienteDTOS);

        comboClientes.setConverter(new StringConverter<ClienteDTO>() {
            @Override
            public String toString(ClienteDTO cliente) {
                if (cliente == null) return "";
                String telefono = cliente.getTelefono() != null ? cliente.getTelefono() : "";
                return cliente.getNombre() + " - " + telefono;
            }
            @Override
            public ClienteDTO fromString(String string) { return null; }
        });

        comboClientes.setCellFactory(listView -> new ListCell<ClienteDTO>() {
            @Override
            protected void updateItem(ClienteDTO cliente, boolean empty) {
                super.updateItem(cliente, empty);
                if (empty || cliente == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    VBox contenedor = new VBox(2);
                    Label lblNombre = new Label(cliente.getNombre());
                    lblNombre.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50; -fx-font-size: 13px;");
                    String telefono = cliente.getTelefono() != null ? cliente.getTelefono() : "Sin teléfono";
                    Label lblDetalles = new Label("📞 " + telefono);
                    lblDetalles.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 11px;");

                    contenedor.getChildren().addAll(lblNombre, lblDetalles);
                    setGraphic(contenedor);
                    setText(null);
                }
            }
        });
        comboClientes.setItems(listaClientes);
    }

    // ─── CONFIGURACIÓN COMBO PAQUETES ─────────────────────────────────────────
    private void configurarComboPaquetes() {
        List<PaqueteDTO> paqueteDTOS = consultarCatalogoUseCase.obtenerTodosLosPaquetes();
        ObservableList<PaqueteDTO> listaPaquetes = FXCollections.observableArrayList(paqueteDTOS);

        comboPaquetes.setItems(listaPaquetes);

        comboPaquetes.setConverter(new StringConverter<PaqueteDTO>() {
            @Override
            public String toString(PaqueteDTO paquete) {
                if (paquete == null) return "";
                return paquete.isActivo() ? paquete.getNombre() : paquete.getNombre() + " (ya no se ofrece)";
            }
            @Override
            public PaqueteDTO fromString(String string) { return null; }
        });

        // También se dispara al asignar el paquete por código (al abrir una cotización guardada).
        comboPaquetes.setOnAction(event -> aplicarPaquete(comboPaquetes.getValue(), null, null, null));
    }

    // ─── COMIDA Y PERSONAS (PAQUETES CON TABLA DE PRECIOS) ──────────────────
    private void configurarOpcionesPaquete() {
        comboPersonas.setConverter(new StringConverter<Integer>() {
            @Override
            public String toString(Integer personas) {
                return personas == null ? "" : personas + " personas";
            }
            @Override
            public Integer fromString(String string) { return null; }
        });
        comboComida.valueProperty().addListener((obs, anterior, nueva) -> {
            if (aplicandoPaquete) return;
            llenarPersonas(comboPaquetes.getValue(), comboPersonas.getValue(), null);
            actualizarPrecioPaquete();
            validarFormularioCompleto();
        });
        comboPersonas.valueProperty().addListener((obs, anterior, nueva) -> {
            if (aplicandoPaquete) return;
            actualizarPrecioPaquete();
            validarFormularioCompleto();
        });
    }

    /**
     * Muestra el paquete elegido y, si su precio depende de la comida y las personas, llena
     * esos combos. Conserva la comida y las personas ya elegidas si el paquete nuevo las ofrece.
     *
     * @param comidaId     comida guardada que se debe seleccionar (al abrir una cotización), o null
     * @param comidaNombre su nombre, por si ya no está en la tabla del paquete
     * @param personas     personas guardadas que se deben seleccionar, o null
     */
    private void aplicarPaquete(PaqueteDTO paquete, Long comidaId, String comidaNombre, Integer personas) {
        aplicandoPaquete = true;
        try {
            Long comidaDeseada = comidaId != null ? comidaId
                : (comboComida.getValue() != null ? comboComida.getValue().id() : null);
            Integer personasDeseadas = personas != null ? personas : comboPersonas.getValue();
            boolean conTabla = paquete != null && paquete.isTablaPrecios();

            boxOpcionesPaquete.setVisible(conTabla);
            boxOpcionesPaquete.setManaged(conTabla);
            if (!conTabla) {
                comboComida.getItems().clear();
                comboComida.setValue(null);
                comboPersonas.getItems().clear();
                comboPersonas.setValue(null);
            } else {
                List<OpcionComida> opciones = new ArrayList<>();
                for (PaquetePrecioDTO p : paquete.getPrecios()) {
                    if (opciones.stream().noneMatch(o -> o.id().equals(p.getComidaId()))) {
                        opciones.add(new OpcionComida(p.getComidaId(), p.getComidaNombre()));
                    }
                }
                opciones.sort(java.util.Comparator.comparing(OpcionComida::nombre, String.CASE_INSENSITIVE_ORDER));
                if (comidaId != null && opciones.stream().noneMatch(o -> o.id().equals(comidaId))) {
                    opciones.add(new OpcionComida(comidaId, comidaNombre != null ? comidaNombre : "Comida " + comidaId));
                }
                comboComida.getItems().setAll(opciones);
                comboComida.setValue(opciones.stream()
                    .filter(o -> o.id().equals(comidaDeseada)).findFirst().orElse(null));
                llenarPersonas(paquete, personasDeseadas, personas);
            }

            if (paquete == null) {
                lblNombrePaquete.setText("Seleccione un paquete");
                lblDetallesPaquete.setText("Los detalles aparecerán aquí");
            } else {
                lblNombrePaquete.setText(paquete.isActivo() ? paquete.getNombre() : paquete.getNombre() + " (ya no se ofrece)");
                lblDetallesPaquete.setText(paquete.getDescripcion() != null && !paquete.getDescripcion().isBlank()
                    ? paquete.getDescripcion() : "Sin detalles adicionales");
            }
        } finally {
            aplicandoPaquete = false;
        }
        actualizarPrecioPaquete();
        validarFormularioCompleto();
    }

    /** Rangos de personas que el paquete ofrece para la comida elegida (o todos si aún no hay comida). */
    private void llenarPersonas(PaqueteDTO paquete, Integer deseadas, Integer guardadas) {
        boolean previo = aplicandoPaquete;
        aplicandoPaquete = true;
        try {
            java.util.TreeSet<Integer> rangos = new java.util.TreeSet<>();
            OpcionComida comida = comboComida.getValue();
            if (paquete != null && paquete.getPrecios() != null) {
                for (PaquetePrecioDTO p : paquete.getPrecios()) {
                    if (comida == null || comida.id().equals(p.getComidaId())) rangos.add(p.getPersonas());
                }
            }
            if (guardadas != null) rangos.add(guardadas);
            comboPersonas.getItems().setAll(rangos);
            comboPersonas.setValue(deseadas != null && rangos.contains(deseadas) ? deseadas : null);
        } finally {
            aplicandoPaquete = previo;
        }
    }

    /** Un paquete con tabla de precios necesita comida y número de personas. */
    private boolean faltaComidaOPersonas() {
        PaqueteDTO paquete = comboPaquetes == null ? null : comboPaquetes.getValue();
        return paquete != null && paquete.isTablaPrecios()
            && (comboComida.getValue() == null || comboPersonas.getValue() == null);
    }

    /**
     * Precio del paquete con la selección actual. Lo calcula el mismo caso de uso que usa el
     * servidor al guardar, con el descuento que toque por la fecha del evento; si la selección
     * es la de la cotización abierta, es su precio pactado. La tarjeta del paquete muestra el
     * precio de lista; el descuento va en el ticket, arriba del total.
     */
    private void actualizarPrecioPaquete() {
        if (aplicandoPaquete || comboPaquetes == null) return;
        PaqueteDTO paquete = comboPaquetes.getValue();
        precioActual = null;
        lblPrecioPaquete.setTooltip(null);

        if (paquete == null) {
            lblPrecioPaquete.setText("$0.00");
        } else {
            Long comidaId = comboComida.getValue() != null ? comboComida.getValue().id() : null;
            Integer personas = comboPersonas.getValue();
            if (!paquete.isTablaPrecios()) {
                comidaId = null;
                personas = null;
            }
            boolean esLaGuardada = seleccionGuardada != null
                    && seleccionGuardada.coincide(paquete.getId(), comidaId, personas);
            // Con la selección guardada, el paquete como se vendió (lo que dice su contrato);
            // con otra, el paquete como está hoy, que es con lo que se volvería a cotizar.
            String descripcion = esLaGuardada && seleccionGuardada.descripcionVendida() != null
                    ? seleccionGuardada.descripcionVendida() : paquete.getDescripcion();
            lblDetallesPaquete.setText(descripcion != null && !descripcion.isBlank() ? descripcion : "Sin detalles adicionales");
            if (!esLaGuardada && paquete.isTablaPrecios() && (comidaId == null || personas == null)) {
                lblPrecioPaquete.setText("Desde " + TablaPreciosPaquete.dinero(paquete.getPrecioDesde()));
            } else {
                try {
                    SolicitudPrecioPaquete solicitud = new SolicitudPrecioPaquete(paquete.getId(), comidaId, personas,
                        datePickerFecha != null ? datePickerFecha.getValue() : null);
                    PrecioPaquete precio = calcularPrecioPaqueteUseCase.calcularParaCotizacion(
                        isModoEdicion() ? getCotizacionEnEdicionId() : null, solicitud);
                    precioActual = precio;
                    lblPrecioPaquete.setText(TablaPreciosPaquete.dinero(precio.precioLista()));
                } catch (CotizacionException e) {
                    lblPrecioPaquete.setText("—");
                    lblPrecioPaquete.setTooltip(new Tooltip(e.getMessage()));
                }
            }
        }
        quitarMejorasQueNoAplican();
        refrescarMejoras();
        actualizarTotalEstimado();
    }

    // ─── MEJORAS AL PAQUETE ──────────────────────────────────────────────────

    /**
     * Servicios que incluye el paquete con la selección actual: con la selección guardada, lo que
     * incluía al venderse; con otra, el paquete como está hoy (con eso se vuelve a cotizar al guardar).
     */
    private List<PaqueteServicioDTO> serviciosIncluidosDeLaSeleccion() {
        PaqueteDTO paquete = comboPaquetes == null ? null : comboPaquetes.getValue();
        if (paquete == null) return List.of();
        Long comidaId = paquete.isTablaPrecios() && comboComida.getValue() != null ? comboComida.getValue().id() : null;
        Integer personas = paquete.isTablaPrecios() ? comboPersonas.getValue() : null;
        List<PaqueteServicioDTO> incluidos;
        if (seleccionGuardada != null && seleccionGuardada.incluidosVendidos() != null
                && seleccionGuardada.coincide(paquete.getId(), comidaId, personas)) {
            incluidos = seleccionGuardada.incluidosVendidos();
        } else {
            incluidos = paquete.getServicios() != null ? paquete.getServicios() : List.of();
        }
        return incluidos.stream()
            .filter(i -> i != null && i.getServicio() != null && i.getServicio().getId() != null)
            .toList();
    }

    private boolean tieneMejora(PaqueteServicioDTO incluido) {
        return mejorasSeleccionadas.stream()
            .anyMatch(m -> java.util.Objects.equals(m.getServicioOriginalId(), incluido.getServicio().getId()));
    }

    /**
     * Al cambiar de paquete (o de comida o personas, que vuelven a tomar lo que incluye el paquete
     * hoy) se quitan las mejoras de servicios que ya no incluye, y se avisa cuáles.
     */
    private void quitarMejorasQueNoAplican() {
        if (mejorasSeleccionadas.isEmpty()) return;
        java.util.Set<Long> incluidos = serviciosIncluidosDeLaSeleccion().stream()
            .map(i -> i.getServicio().getId())
            .collect(java.util.stream.Collectors.toSet());
        List<MejoraServicioDTO> quitadas = mejorasSeleccionadas.stream()
            .filter(m -> !incluidos.contains(m.getServicioOriginalId()))
            .toList();
        if (quitadas.isEmpty()) return;
        mejorasSeleccionadas.removeAll(quitadas);
        String lista = quitadas.stream()
            .map(m -> "• " + m.getNombreMejora() + " (en lugar de " + m.getNombreOriginal() + ")")
            .collect(java.util.stream.Collectors.joining("\n"));
        Platform.runLater(() -> {
            Alert aviso = new Alert(Alert.AlertType.INFORMATION);
            aviso.setTitle("Mejoras al paquete");
            aviso.setHeaderText("Se quitaron mejoras del paquete");
            aviso.setContentText("El paquete elegido ya no incluye el servicio que cambiaban:\n" + lista);
            aviso.showAndWait();
        });
    }

    /** Muestra las mejoras capturadas, cada una con su botón para quitarla. */
    private void refrescarMejoras() {
        if (boxMejoras == null) return;
        List<PaqueteServicioDTO> incluidos = serviciosIncluidosDeLaSeleccion();
        boolean mostrar = !incluidos.isEmpty() || !mejorasSeleccionadas.isEmpty();
        boxMejoras.setVisible(mostrar);
        boxMejoras.setManaged(mostrar);
        boolean quedanPorMejorar = incluidos.stream().anyMatch(i -> !tieneMejora(i));
        btnMejorarServicio.setDisable(soloLectura || !quedanPorMejorar);
        boolean sinMejoras = mejorasSeleccionadas.isEmpty();
        lblSinMejoras.setVisible(sinMejoras && !soloLectura);
        lblSinMejoras.setManaged(sinMejoras && !soloLectura);

        List<javafx.scene.Node> filas = new ArrayList<>();
        for (MejoraServicioDTO mejora : mejorasSeleccionadas) {
            Button btnQuitar = new Button();
            SVGPath icono = new SVGPath();
            icono.setContent("M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z");
            icono.setFill(javafx.scene.paint.Color.web("#e74c3c"));
            btnQuitar.setGraphic(icono);
            btnQuitar.setStyle("-fx-background-color: transparent; -fx-cursor: hand;");
            btnQuitar.setTooltip(new Tooltip("Quitar esta mejora"));
            btnQuitar.setDisable(soloLectura);
            btnQuitar.setOnAction(e -> {
                mejorasSeleccionadas.remove(mejora);
                refrescarMejoras();
                actualizarTotalEstimado();
            });

            Label lblNombre = new Label(mejora.getNombreMejora());
            lblNombre.setWrapText(true);
            lblNombre.setStyle("-fx-text-fill: #2c3e50; -fx-font-weight: bold;");
            Label lblEnLugar = new Label("en lugar de " + mejora.getNombreOriginal());
            lblEnLugar.setWrapText(true);
            lblEnLugar.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 11px;");
            VBox textos = new VBox(1, lblNombre, lblEnLugar);
            HBox.setHgrow(textos, Priority.ALWAYS);
            Label lblPrecio = new Label("+" + TablaPreciosPaquete.dinero(mejora.getPrecio()));
            lblPrecio.setMinWidth(Region.USE_PREF_SIZE);
            lblPrecio.setStyle("-fx-text-fill: #2c3e50; -fx-font-weight: bold;");

            HBox fila = new HBox(10, btnQuitar, textos, lblPrecio);
            fila.setAlignment(Pos.CENTER_LEFT);
            fila.setStyle("-fx-background-color: #f7f9fb; -fx-background-radius: 6; -fx-padding: 4 10 4 4;");
            filas.add(fila);
        }
        listaMejoras.getChildren().setAll(filas);
        refrescarHorasPaquete();
    }

    // ─── HORAS DEL PAQUETE ───────────────────────────────────────────────────

    /**
     * Un servicio que entrega el paquete: {@code servicioId} es el que incluye el paquete (sus datos
     * van por él) y {@code nombre} el que se entrega (la mejora, si la hay).
     */
    private record ServicioDelPaquete(Long servicioId, String nombre) {
    }

    /** Lo que entrega el paquete con la selección actual: sus servicios (con las mejoras) y la comida. */
    private List<ServicioDelPaquete> serviciosDelPaqueteParaHoras() {
        List<ServicioDelPaquete> servicios = new ArrayList<>();
        for (PaqueteServicioDTO incluido : serviciosIncluidosDeLaSeleccion()) {
            Long id = incluido.getServicio().getId();
            String nombre = mejorasSeleccionadas.stream()
                .filter(m -> java.util.Objects.equals(m.getServicioOriginalId(), id))
                .map(MejoraServicioDTO::getNombreMejora)
                .findFirst().orElse(incluido.getServicio().getNombre());
            if (incluido.getCantidad() > 1) nombre = nombre + " (" + incluido.getCantidad() + ")";
            servicios.add(new ServicioDelPaquete(id, nombre));
        }
        PaqueteDTO paquete = comboPaquetes == null ? null : comboPaquetes.getValue();
        if (paquete != null && paquete.isTablaPrecios() && comboComida != null && comboComida.getValue() != null) {
            OpcionComida comida = comboComida.getValue();
            Integer personas = comboPersonas != null ? comboPersonas.getValue() : null;
            servicios.add(new ServicioDelPaquete(comida.id(),
                "Comida: " + comida.nombre() + (personas != null ? " (" + personas + ")" : "")));
        }
        return servicios;
    }

    /** Muestra la hora y lo pedido de cada servicio del paquete (lo que pasa a la logística y al contrato). */
    private void refrescarHorasPaquete() {
        if (boxHorasPaquete == null) return;
        List<ServicioDelPaquete> servicios = serviciosDelPaqueteParaHoras();
        boolean mostrar = !servicios.isEmpty();
        boxHorasPaquete.setVisible(mostrar);
        boxHorasPaquete.setManaged(mostrar);
        btnHorasPaquete.setText(soloLectura ? "Ver horas" : "Capturar horas");

        List<javafx.scene.Node> filas = new ArrayList<>();
        for (ServicioDelPaquete servicio : servicios) {
            DatosServicioPaqueteDTO datos = datosPaquete.get(servicio.servicioId());
            java.time.LocalTime hora = datos != null ? datos.getHoraLlegada() : null;
            Label lblHora = new Label(hora != null ? ComboHoras.texto(hora) : "Sin hora");
            lblHora.setMinWidth(70);
            lblHora.getStyleClass().add(hora != null ? "hora-paquete" : "hora-paquete-vacia");
            Label lblNombre = new Label(servicio.nombre());
            lblNombre.setStyle("-fx-text-fill: #2c3e50;");
            lblNombre.setMinWidth(Region.USE_PREF_SIZE);
            HBox fila = new HBox(8, lblHora, lblNombre);
            String especificaciones = datos != null ? datos.getEspecificaciones() : null;
            if (especificaciones != null && !especificaciones.isBlank()) {
                Label lblEspec = new Label("· " + especificaciones.trim());
                lblEspec.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 11px;");
                lblEspec.setTextOverrun(OverrunStyle.ELLIPSIS);
                lblEspec.setMinWidth(0);
                HBox.setHgrow(lblEspec, Priority.ALWAYS);
                fila.getChildren().add(lblEspec);
                Tooltip.install(fila, new Tooltip(especificaciones.trim()));
            }
            fila.setAlignment(Pos.CENTER_LEFT);
            filas.add(fila);
        }
        listaHorasPaquete.getChildren().setAll(filas);
    }

    /** Captura la hora de llegada y las especificaciones de cada servicio del paquete. */
    @FXML
    private void abrirDialogoHorasPaquete() {
        List<ServicioDelPaquete> servicios = serviciosDelPaqueteParaHoras();
        if (servicios.isEmpty()) return;

        Dialog<Boolean> dialog = new Dialog<>();
        dialog.setTitle("Horas del paquete");
        ButtonType guardarButtonType = new ButtonType(soloLectura ? "Cerrar" : "Aplicar", ButtonBar.ButtonData.OK_DONE);
        if (soloLectura) {
            dialog.getDialogPane().getButtonTypes().add(guardarButtonType);
        } else {
            dialog.getDialogPane().getButtonTypes().addAll(guardarButtonType, ButtonType.CANCEL);
        }

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        ColumnConstraints colNombre = new ColumnConstraints();
        colNombre.setPrefWidth(230);
        ColumnConstraints colHora = new ColumnConstraints();
        colHora.setPrefWidth(150);
        ColumnConstraints colEspec = new ColumnConstraints();
        colEspec.setHgrow(Priority.ALWAYS);
        colEspec.setPrefWidth(300);
        grid.getColumnConstraints().addAll(colNombre, colHora, colEspec);
        grid.add(etiqueta("SERVICIO", "label-pequeno"), 0, 0);
        grid.add(etiqueta("HORA DE LLEGADA", "label-pequeno"), 1, 0);
        grid.add(etiqueta("ESPECIFICACIONES (SABORES, COLORES...)", "label-pequeno"), 2, 0);

        java.util.Map<Long, ComboBox<java.time.LocalTime>> horas = new java.util.LinkedHashMap<>();
        java.util.Map<Long, TextField> especificaciones = new java.util.LinkedHashMap<>();
        int fila = 1;
        for (ServicioDelPaquete servicio : servicios) {
            DatosServicioPaqueteDTO datos = datosPaquete.get(servicio.servicioId());
            Label lblNombre = new Label(servicio.nombre());
            lblNombre.setWrapText(true);
            lblNombre.setStyle("-fx-text-fill: #2c3e50; -fx-font-weight: bold;");

            ComboBox<java.time.LocalTime> comboHora = new ComboBox<>();
            ComboHoras.configurarLlegada(comboHora);
            comboHora.setMaxWidth(Double.MAX_VALUE);
            comboHora.setValue(datos != null ? datos.getHoraLlegada() : null);
            comboHora.setDisable(soloLectura);

            TextField txtEspec = ModalHelper.campoTexto("Opcional");
            txtEspec.setText(datos != null && datos.getEspecificaciones() != null ? datos.getEspecificaciones() : "");
            txtEspec.setEditable(!soloLectura);
            txtEspec.setTextFormatter(new TextFormatter<String>(cambio ->
                cambio.getControlNewText().length() <= 500 ? cambio : null));

            grid.add(lblNombre, 0, fila);
            grid.add(comboHora, 1, fila);
            grid.add(txtEspec, 2, fila);
            horas.put(servicio.servicioId(), comboHora);
            especificaciones.put(servicio.servicioId(), txtEspec);
            fila++;
        }

        Label lblAyuda = etiqueta("La hora y lo que se pide pasan a la logística del evento y al pedido de la semana. "
            + "Para quitar una hora, elija «Sin hora» al inicio de la lista.", "texto-ayuda");
        lblAyuda.setWrapText(true);
        lblAyuda.setMinHeight(Region.USE_PREF_SIZE);

        VBox contenido = new VBox(12,
            ModalHelper.encabezado("Horas del paquete",
                "A qué hora llega cada servicio del paquete y lo que pidió el cliente."),
            grid, lblAyuda);
        contenido.setPrefWidth(720);
        dialog.getDialogPane().setContent(contenido);
        ModalHelper.aplicarEstilo(dialog, btnHorasPaquete.getScene().getWindow());

        dialog.setResultConverter(boton -> boton == guardarButtonType && !soloLectura);
        dialog.showAndWait().ifPresent(aplicar -> {
            if (!aplicar) return;
            for (ServicioDelPaquete servicio : servicios) {
                java.time.LocalTime hora = horas.get(servicio.servicioId()).getValue();
                String texto = especificaciones.get(servicio.servicioId()).getText();
                texto = texto == null || texto.isBlank() ? null : texto.trim();
                if (hora == null && texto == null) {
                    datosPaquete.remove(servicio.servicioId());
                } else {
                    datosPaquete.put(servicio.servicioId(), new DatosServicioPaqueteDTO(servicio.servicioId(), hora, texto));
                }
            }
            refrescarHorasPaquete();
        });
    }

    @FXML
    private void abrirDialogoMejora() {
        List<PaqueteServicioDTO> porMejorar = serviciosIncluidosDeLaSeleccion().stream()
            .filter(i -> !tieneMejora(i))
            .toList();
        if (porMejorar.isEmpty()) {
            mostrarError("El paquete no tiene servicios incluidos por mejorar.");
            return;
        }
        List<ServicioDTO> catalogo = consultarCatalogoUseCase.obtenerServiciosParaMejora();
        if (catalogo.isEmpty()) {
            mostrarError("No hay servicios en el catálogo por los cuales cambiar uno del paquete.");
            return;
        }

        Dialog<MejoraServicioDTO> dialog = new Dialog<>();
        dialog.setTitle("Mejorar un servicio incluido");
        ButtonType agregarButtonType = new ButtonType("Agregar mejora", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, agregarButtonType);

        // Servicio del paquete que se cambia
        ComboBox<PaqueteServicioDTO> comboOriginal = new ComboBox<>(FXCollections.observableArrayList(porMejorar));
        comboOriginal.getStyleClass().add("combo-box-base");
        comboOriginal.setPromptText("Elija el servicio del paquete...");
        comboOriginal.setConverter(new StringConverter<PaqueteServicioDTO>() {
            @Override
            public String toString(PaqueteServicioDTO i) {
                if (i == null) return "";
                return i.getServicio().getNombre() + (i.getCantidad() > 1 ? " (x" + i.getCantidad() + ")" : "");
            }
            @Override
            public PaqueteServicioDTO fromString(String string) { return null; }
        });
        if (porMejorar.size() == 1) {
            comboOriginal.setValue(porMejorar.get(0));
        }

        // Servicio que se entrega en su lugar, con búsqueda como en los extras
        SearchableComboBox<ServicioDTO> comboMejora = new SearchableComboBox<>(FXCollections.observableArrayList(catalogo));
        comboMejora.setPromptText("Buscar servicio por nombre...");
        comboMejora.setConverter(new StringConverter<ServicioDTO>() {
            @Override
            public String toString(ServicioDTO servicio) {
                return servicio == null ? "" : servicio.getNombre();
            }
            @Override
            public ServicioDTO fromString(String string) { return null; }
        });
        comboMejora.setVisibleRowCount(8);
        comboMejora.setCellFactory(listView -> new ListCell<ServicioDTO>() {
            @Override
            protected void updateItem(ServicioDTO servicio, boolean empty) {
                super.updateItem(servicio, empty);
                if (empty || servicio == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    Label lblNombre = new Label(servicio.getNombre());
                    lblNombre.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50; -fx-font-size: 13px;");
                    Label lblPrecio = new Label(servicio.getPrecio() > 0 ? String.format("$%,.2f", servicio.getPrecio()) : "Incluido");
                    lblPrecio.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 12px;");
                    lblPrecio.setMinWidth(Region.USE_PREF_SIZE);
                    Region espacio = new Region();
                    HBox.setHgrow(espacio, Priority.ALWAYS);
                    HBox fila = new HBox(16, lblNombre, espacio, lblPrecio);
                    fila.setAlignment(Pos.CENTER_LEFT);
                    setGraphic(fila);
                    setText(null);
                }
            }
        });

        Label lblDescripcion = new Label("Seleccione un servicio para ver su descripción.");
        lblDescripcion.setWrapText(true);
        lblDescripcion.setMinHeight(Region.USE_PREF_SIZE);
        lblDescripcion.getStyleClass().addAll("descripcion-servicio-texto", "descripcion-servicio-vacia");
        VBox cajaDescripcion = new VBox(3, etiqueta("DESCRIPCIÓN DEL SERVICIO", "label-pequeno"), lblDescripcion);
        cajaDescripcion.getStyleClass().add("descripcion-servicio");

        // Lo que se cobra: la diferencia acordada (los incluidos no tienen precio propio en el catálogo)
        Label lblPrecioCatalogo = etiqueta("—", "resumen-cobro-valor");
        VBox bloqueCatalogo = new VBox(2, etiqueta("PRECIO DE CATÁLOGO DEL NUEVO", "label-pequeno"), lblPrecioCatalogo);
        TextField txtDiferencia = ModalHelper.campoTexto("0.00");
        txtDiferencia.setPrefWidth(140);
        txtDiferencia.setTextFormatter(new TextFormatter<>(change ->
            change.getControlNewText().matches("\\d{0,7}(\\.\\d{0,2})?") ? change : null));
        VBox bloqueDiferencia = new VBox(2, etiqueta("DIFERENCIA A COBRAR ($) *", "label-pequeno"), txtDiferencia);
        Region espacioResumen = new Region();
        HBox.setHgrow(espacioResumen, Priority.ALWAYS);
        HBox resumenCobro = new HBox(bloqueCatalogo, espacioResumen, bloqueDiferencia);
        resumenCobro.setAlignment(Pos.CENTER_LEFT);
        resumenCobro.getStyleClass().add("resumen-cobro");
        Label lblAyuda = etiqueta("Escriba solo lo que acordó cobrar de más con el cliente (puede ser $0). "
            + "La logística del evento llevará el servicio nuevo en lugar del incluido.", "texto-ayuda");
        lblAyuda.setWrapText(true);
        lblAyuda.setMinHeight(Region.USE_PREF_SIZE);
        Label lblError = etiqueta("", "texto-ayuda");
        lblError.setStyle("-fx-text-fill: #c0392b;");
        lblError.setWrapText(true);
        lblError.setVisible(false);
        lblError.setManaged(false);

        VBox contenido = new VBox(12,
            ModalHelper.encabezado("Mejorar un servicio incluido",
                "Cambie un servicio del paquete por otro del catálogo y cobre solo la diferencia."),
            ModalHelper.campo("SERVICIO DEL PAQUETE QUE SE CAMBIA *", comboOriginal),
            ModalHelper.campo("CAMBIARLO POR *", comboMejora),
            cajaDescripcion, resumenCobro, lblAyuda, lblError);
        contenido.setPrefWidth(520);
        dialog.getDialogPane().setContent(contenido);
        ModalHelper.aplicarEstilo(dialog, btnMejorarServicio.getScene().getWindow());

        Button agregarBtn = (Button) dialog.getDialogPane().lookupButton(agregarButtonType);
        agregarBtn.setDisable(true);

        Runnable validar = () -> {
            PaqueteServicioDTO original = comboOriginal.getValue();
            ServicioDTO nuevo = comboMejora.getValue();
            boolean mismo = original != null && nuevo != null
                && java.util.Objects.equals(original.getServicio().getId(), nuevo.getId());
            lblError.setText(mismo ? "Elija un servicio distinto al que ya incluye el paquete." : "");
            lblError.setVisible(mismo);
            lblError.setManaged(mismo);
            String diferencia = txtDiferencia.getText();
            agregarBtn.setDisable(original == null || nuevo == null || mismo
                || diferencia == null || diferencia.isBlank() || diferencia.equals("."));
        };
        comboMejora.valueProperty().addListener((obs, anterior, servicio) -> {
            boolean sinDescripcion = servicio == null || servicio.getDescripcion() == null || servicio.getDescripcion().isBlank();
            lblDescripcion.setText(servicio == null ? "Seleccione un servicio para ver su descripción."
                : sinDescripcion ? "Este servicio no tiene descripción en el catálogo."
                : servicio.getDescripcion().trim());
            if (sinDescripcion) {
                if (!lblDescripcion.getStyleClass().contains("descripcion-servicio-vacia")) {
                    lblDescripcion.getStyleClass().add("descripcion-servicio-vacia");
                }
            } else {
                lblDescripcion.getStyleClass().remove("descripcion-servicio-vacia");
            }
            lblPrecioCatalogo.setText(servicio == null ? "—"
                : servicio.getPrecio() > 0 ? String.format("$%,.2f", servicio.getPrecio()) : "Sin precio (incluido)");
            validar.run();
            // La descripción puede ocupar más renglones: el diálogo se ajusta (si sigue abierto).
            Platform.runLater(() -> {
                javafx.scene.Scene escena = dialog.getDialogPane().getScene();
                if (escena != null && escena.getWindow() != null) escena.getWindow().sizeToScene();
            });
        });
        comboOriginal.valueProperty().addListener((obs, anterior, nuevo) -> validar.run());
        txtDiferencia.textProperty().addListener((obs, anterior, nuevo) -> validar.run());

        dialog.setResultConverter(boton -> {
            PaqueteServicioDTO original = comboOriginal.getValue();
            ServicioDTO nuevo = comboMejora.getValue();
            if (boton != agregarButtonType || original == null || nuevo == null) {
                return null;
            }
            MejoraServicioDTO mejora = new MejoraServicioDTO();
            mejora.setServicioOriginalId(original.getServicio().getId());
            mejora.setNombreOriginal(original.getServicio().getNombre());
            mejora.setServicioMejoraId(nuevo.getId());
            mejora.setNombreMejora(nuevo.getNombre());
            mejora.setPrecio(Double.parseDouble(txtDiferencia.getText()));
            return mejora;
        });

        dialog.showAndWait().ifPresent(mejora -> {
            mejorasSeleccionadas.add(mejora);
            refrescarMejoras();
            actualizarTotalEstimado();
        });
    }

    // ─── DESCUENTO ESPECIAL ──────────────────────────────────────────────────

    /**
     * Descuento puntual que da quien cotiza (p. ej. a un conocido), aparte de los automáticos por
     * fecha. Se aplica al subtotal (paquete, extras y mejoras) y siempre lleva un motivo.
     */
    @FXML
    private void abrirDialogoDescuentoEspecial() {
        double subtotal = totalConLaCaptura(null, null).subtotal();
        boolean yaTiene = descuentoEspecialTipo != null;

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Descuento especial");
        ButtonType aplicarButtonType = new ButtonType(yaTiene ? "Guardar descuento" : "Aplicar descuento",
            ButtonBar.ButtonData.OK_DONE);
        ButtonType quitarButtonType = new ButtonType("Quitar descuento", ButtonBar.ButtonData.LEFT);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, aplicarButtonType);
        if (yaTiene) {
            dialog.getDialogPane().getButtonTypes().add(quitarButtonType);
        }

        TextField txtMotivo = ModalHelper.campoTexto("Ej. Conocido de la familia");
        txtMotivo.setText(descuentoEspecialMotivo != null ? descuentoEspecialMotivo : "");
        txtMotivo.setTextFormatter(new TextFormatter<>(change ->
            change.getControlNewText().length() <= DescuentoEspecial.MOTIVO_MAXIMO ? change : null));

        ToggleButton opPorcentaje = new ToggleButton("Porcentaje");
        ToggleButton opMontoFijo = new ToggleButton("Cantidad fija");
        ToggleGroup grupoTipo = new ToggleGroup();
        for (ToggleButton opcion : List.of(opPorcentaje, opMontoFijo)) {
            opcion.getStyleClass().add("opcion-pastilla");
            opcion.setToggleGroup(grupoTipo);
        }
        // Siempre queda uno elegido: un clic en el elegido no lo apaga.
        grupoTipo.selectedToggleProperty().addListener((obs, anterior, nueva) -> {
            if (nueva == null && anterior != null) anterior.setSelected(true);
        });
        (descuentoEspecialTipo == TipoDescuento.MONTO_FIJO ? opMontoFijo : opPorcentaje).setSelected(true);

        TextField txtValor = ModalHelper.campoTexto("0");
        txtValor.setPrefWidth(140);
        txtValor.setTextFormatter(new TextFormatter<>(change ->
            change.getControlNewText().matches("\\d{0,7}(\\.\\d{0,2})?") ? change : null));
        if (descuentoEspecialValor != null) {
            // Sin decimales de más ni separador de miles, que el campo no acepta: 10, 12.5, 1500.
            txtValor.setText(new java.math.BigDecimal(String.valueOf(descuentoEspecialValor))
                .stripTrailingZeros().toPlainString());
        }
        Label lblValor = etiqueta("PORCENTAJE (%) *", "label-pequeno");
        VBox campoValor = new VBox(5, lblValor, txtValor);
        HBox filaTipo = new HBox(8, opPorcentaje, opMontoFijo);
        filaTipo.setAlignment(Pos.CENTER_LEFT);
        Region espacioTipo = new Region();
        HBox.setHgrow(espacioTipo, Priority.ALWAYS);
        HBox filaValor = new HBox(12, new VBox(5, etiqueta("TIPO DE DESCUENTO", "label-pequeno"), filaTipo),
            espacioTipo, campoValor);
        filaValor.setAlignment(Pos.BOTTOM_LEFT);

        // Cómo queda: subtotal, descuento y total
        Label lblSubtotal = etiqueta(TablaPreciosPaquete.dinero(subtotal), "resumen-cobro-valor");
        Label lblDescuento = etiqueta("−$0.00", "resumen-cobro-valor");
        lblDescuento.setStyle("-fx-text-fill: #1e8449;");
        Label lblTotal = etiqueta(TablaPreciosPaquete.dinero(subtotal), "resumen-cobro-total");
        VBox bloqueTotal = new VBox(2, etiqueta("TOTAL CON DESCUENTO", "label-pequeno"), lblTotal);
        bloqueTotal.setAlignment(Pos.CENTER_RIGHT);
        Region espacioResumen = new Region();
        HBox.setHgrow(espacioResumen, Priority.ALWAYS);
        HBox resumen = new HBox(24,
            new VBox(2, etiqueta("SUBTOTAL", "label-pequeno"), lblSubtotal),
            new VBox(2, etiqueta("DESCUENTO", "label-pequeno"), lblDescuento),
            espacioResumen, bloqueTotal);
        resumen.setAlignment(Pos.CENTER_LEFT);
        resumen.getStyleClass().add("resumen-cobro");

        Label lblError = etiqueta("", "texto-ayuda");
        lblError.setStyle("-fx-text-fill: #c0392b;");
        lblError.setWrapText(true);
        lblError.setMinHeight(Region.USE_PREF_SIZE);

        VBox contenido = new VBox(14,
            ModalHelper.encabezado("Descuento especial",
                "Un descuento puntual, p. ej. a un conocido. Se aplica al total de la cotización (paquete, extras "
                    + "y mejoras), aparte del descuento automático por fecha, y sale en el contrato con su motivo."),
            ModalHelper.campo("MOTIVO *", txtMotivo), filaValor, resumen, lblError);
        contenido.setPrefWidth(520);
        dialog.getDialogPane().setContent(contenido);
        ModalHelper.aplicarEstilo(dialog, btnDescuentoEspecial.getScene().getWindow());
        Button aplicarBtn = (Button) dialog.getDialogPane().lookupButton(aplicarButtonType);
        if (yaTiene && dialog.getDialogPane().lookupButton(quitarButtonType) instanceof Button quitarBtn) {
            quitarBtn.getStyleClass().setAll("button", "boton-texto-rojo");
        }

        java.util.function.Supplier<TipoDescuento> tipo = () ->
            opMontoFijo.isSelected() ? TipoDescuento.MONTO_FIJO : TipoDescuento.PORCENTAJE;
        java.util.function.Supplier<Double> valor = () -> {
            String texto = txtValor.getText();
            return texto == null || texto.isBlank() || texto.equals(".") ? null : Double.valueOf(texto);
        };
        Runnable actualizar = () -> {
            lblValor.setText(tipo.get() == TipoDescuento.PORCENTAJE ? "PORCENTAJE (%) *" : "CANTIDAD ($) *");
            double monto = DescuentoEspecial.monto(tipo.get(), valor.get(), subtotal);
            lblDescuento.setText("−" + TablaPreciosPaquete.dinero(monto));
            lblTotal.setText(TablaPreciosPaquete.dinero(subtotal - monto));
            String error = null;
            try {
                DescuentoEspecial.validar(txtMotivo.getText(), tipo.get(), valor.get(), subtotal);
            } catch (CotizacionException e) {
                error = e.getMessage();
            }
            lblError.setText(error != null ? error : "");
            lblError.setVisible(error != null);
            lblError.setManaged(error != null);
            aplicarBtn.setDisable(error != null);
        };
        grupoTipo.selectedToggleProperty().addListener((obs, anterior, nueva) -> actualizar.run());
        txtValor.textProperty().addListener((obs, anterior, nuevo) -> actualizar.run());
        txtMotivo.textProperty().addListener((obs, anterior, nuevo) -> actualizar.run());
        actualizar.run();
        dialog.setOnShown(e -> Platform.runLater(txtMotivo::requestFocus));

        dialog.showAndWait().ifPresent(boton -> {
            if (boton == aplicarButtonType) {
                descuentoEspecialMotivo = txtMotivo.getText().trim();
                descuentoEspecialTipo = tipo.get();
                descuentoEspecialValor = valor.get();
            } else if (boton == quitarButtonType) {
                descuentoEspecialMotivo = null;
                descuentoEspecialTipo = null;
                descuentoEspecialValor = null;
            } else {
                return;
            }
            actualizarTotalEstimado();
        });
    }

    // ─── CONFIGURACIÓN LISTA SERVICIOS EXTRAS ──────────
    private void configurarListaServiciosExtras() {
        if (listaServiciosExtras != null) {
            listaServiciosExtras.setItems(extrasSeleccionados);

            // Formato visual para agregar el ícono de basura y el texto
            listaServiciosExtras.setCellFactory(lv -> new ListCell<DetalleCotizacionDTO>() {
                @Override
                protected void updateItem(DetalleCotizacionDTO item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setGraphic(null);
                        setText(null);
                        setOnMouseClicked(null);
                    } else {
                        HBox hbox = new HBox(10);
                        hbox.setAlignment(Pos.CENTER_LEFT);
                        
                        // Botón de basurita
                        Button btnDelete = new Button();
                        javafx.scene.shape.SVGPath trashIcon = new javafx.scene.shape.SVGPath();
                        trashIcon.setContent("M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z");
                        trashIcon.setFill(javafx.scene.paint.Color.web("#e74c3c"));
                        btnDelete.setGraphic(trashIcon);
                        btnDelete.setStyle("-fx-background-color: transparent; -fx-cursor: hand;");
                        btnDelete.setOnAction(e -> {
                            extrasSeleccionados.removeIf(s -> s == item);
                            actualizarTotalEstimado();
                        });
                        btnDelete.setTooltip(new Tooltip("Quitar este extra"));

                        // Botón de lápiz: cambiar la hora y lo que se pidió sin quitar el extra
                        Button btnEditar = new Button();
                        javafx.scene.shape.SVGPath lapiz = new javafx.scene.shape.SVGPath();
                        lapiz.setContent("M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34c-.39-.39-1.02-.39-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z");
                        lapiz.setFill(javafx.scene.paint.Color.web("#1a82b8"));
                        btnEditar.setGraphic(lapiz);
                        btnEditar.setStyle("-fx-background-color: transparent; -fx-cursor: hand;");
                        btnEditar.setTooltip(new Tooltip("Cambiar hora y especificaciones"));
                        btnEditar.setOnAction(e -> editarDatosExtra(item));

                        // Texto del servicio
                        int cantidad = Math.max(1, item.getCantidad());
                        Label lblText;
                        if (cantidad > 1) {
                            lblText = new Label(String.format("%s ($%,.2f) × %d = $%,.2f",
                                item.getNombreServicio(), item.getPrecioUnitario(), cantidad,
                                item.getPrecioUnitario() * cantidad));
                        } else {
                            lblText = new Label(String.format("%s (+$%,.2f)",
                                item.getNombreServicio(), item.getPrecioUnitario()));
                        }
                        lblText.setStyle("-fx-text-fill: #2c3e50;");

                        // Un mismo servicio puede ir en varios renglones con datos distintos
                        // (p. ej. bollos de dos sabores): las especificaciones los distinguen.
                        String detalle = java.util.stream.Stream.of(
                                item.getEspecificacionesCliente(), item.getDesgloseOpciones())
                            .filter(t -> t != null && !t.isBlank())
                            .collect(java.util.stream.Collectors.joining(" · "));
                        // La hora de llegada, como en las horas del paquete: si falta, se ve en rojo.
                        Label lblHora = new Label(item.getHoraSugerida() != null
                            ? ComboHoras.texto(item.getHoraSugerida()) : "Sin hora");
                        lblHora.getStyleClass().add(item.getHoraSugerida() != null ? "hora-paquete" : "hora-paquete-vacia");
                        HBox lineaDetalle = new HBox(6, lblHora);
                        lineaDetalle.setAlignment(Pos.CENTER_LEFT);
                        if (!detalle.isEmpty()) {
                            Label lblDetalle = new Label("· " + detalle);
                            lblDetalle.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 11px;");
                            lineaDetalle.getChildren().add(lblDetalle);
                        }
                        VBox textos = new VBox(1, lblText, lineaDetalle);
                        HBox.setHgrow(textos, Priority.ALWAYS);

                        hbox.getChildren().addAll(btnDelete, textos, btnEditar);
                        setGraphic(hbox);
                        setText(null);
                        // Doble clic en el renglón: también se edita.
                        setOnMouseClicked(e -> {
                            if (e.getClickCount() == 2 && !soloLectura) editarDatosExtra(item);
                        });
                    }
                }
            });
        }
    }

    /**
     * Cambia la hora y lo que se pidió de un extra ya agregado, sin quitarlo ni cambiar su precio
     * o cantidad. Al guardar la cotización pasa a la logística (solo lo que cambió).
     */
    private void editarDatosExtra(DetalleCotizacionDTO extra) {
        if (soloLectura || extra == null) return;
        int indice = -1;
        for (int i = 0; i < extrasSeleccionados.size(); i++) {
            if (extrasSeleccionados.get(i) == extra) { indice = i; break; }
        }
        if (indice < 0) return;

        Dialog<DetalleCotizacionDTO> dialog = new Dialog<>();
        dialog.setTitle("Datos del extra");
        ButtonType aplicarButtonType = new ButtonType("Aplicar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(aplicarButtonType, ButtonType.CANCEL);

        ComboBox<LocalTime> comboHora = new ComboBox<>();
        ComboHoras.configurarLlegada(comboHora);
        comboHora.setMaxWidth(Double.MAX_VALUE);
        comboHora.setValue(extra.getHoraSugerida());
        TextField txtEspecificaciones = campoLimitado("Ej. Colores, temática...", extra.getEspecificacionesCliente(), 500);
        TextField txtDesglose = campoLimitado("Opcional", extra.getDesgloseOpciones(), 500);
        TextField txtUbicacion = campoLimitado("Ej. Junto a la pista", extra.getUbicacionMontaje(), 255);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints mitad = new ColumnConstraints();
            mitad.setPercentWidth(50);
            mitad.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(mitad);
        }
        grid.add(ModalHelper.campo("ESPECIFICACIONES / TEMÁTICA", txtEspecificaciones), 0, 0, 2, 1);
        grid.add(ModalHelper.campo("DESGLOSE O VARIEDADES", txtDesglose), 0, 1);
        grid.add(ModalHelper.campo("UBICACIÓN EN SALÓN", txtUbicacion), 1, 1);
        grid.add(ModalHelper.campo("HORA DE ENTREGA / INICIO", comboHora), 0, 2);

        int cantidad = Math.max(1, extra.getCantidad());
        VBox contenido = new VBox(14,
            ModalHelper.encabezado(extra.getNombreServicio() + (cantidad > 1 ? " (" + cantidad + ")" : ""),
                "Cambie la hora o lo que se pidió. El precio y la cantidad se quedan igual."),
            grid);
        contenido.setPrefWidth(520);
        dialog.getDialogPane().setContent(contenido);
        ModalHelper.aplicarEstilo(dialog, listaServiciosExtras.getScene().getWindow());

        dialog.setResultConverter(boton -> {
            if (boton != aplicarButtonType) return null;
            DetalleCotizacionDTO editado = new DetalleCotizacionDTO();
            editado.setId(extra.getId());
            editado.setServicioId(extra.getServicioId());
            editado.setNombreServicio(extra.getNombreServicio());
            editado.setPrecioUnitario(extra.getPrecioUnitario());
            editado.setCantidad(extra.getCantidad());
            editado.setSubtotal(extra.getSubtotal());
            editado.setHoraSugerida(comboHora.getValue());
            editado.setEspecificacionesCliente(textoONull(txtEspecificaciones.getText()));
            editado.setDesgloseOpciones(textoONull(txtDesglose.getText()));
            editado.setUbicacionMontaje(textoONull(txtUbicacion.getText()));
            return editado;
        });
        int posicion = indice;
        dialog.showAndWait().ifPresent(editado -> {
            // Si quedó igual a otro renglón del mismo servicio, se juntan (suman cantidad).
            List<DetalleCotizacionDTO> todos = new ArrayList<>(extrasSeleccionados);
            todos.set(posicion, editado);
            extrasSeleccionados.setAll(ExtrasCotizacion.juntarIguales(todos));
            actualizarTotalEstimado();
        });
    }

    /** Campo de texto con el texto inicial y el límite de caracteres de su columna en la base. */
    private static TextField campoLimitado(String aviso, String texto, int maximo) {
        TextField campo = ModalHelper.campoTexto(aviso);
        campo.setText(texto != null ? texto : "");
        campo.setTextFormatter(new TextFormatter<String>(cambio ->
            cambio.getControlNewText().length() <= maximo ? cambio : null));
        return campo;
    }

    // ─── CÁLCULO DE TOTAL ESTIMADO ────────────────────────────────────────────
    private void actualizarTotalEstimado() {
        TotalCotizacion total = totalConLaCaptura(descuentoEspecialTipo, descuentoEspecialValor);

        if (lblTotalEstimado != null) {
            lblTotalEstimado.setText(String.format("$%,.2f", total.total()));
        }
        actualizarTicket(total);
    }

    /** Total con lo capturado en pantalla y el descuento especial indicado (la misma regla que al guardar). */
    private TotalCotizacion totalConLaCaptura(TipoDescuento tipoDescuento, Double valorDescuento) {
        return calcularTotalCotizacionUseCase.ejecutar(
            precioActual != null ? precioActual.precio() : 0, new ArrayList<>(extrasSeleccionados),
            mejorasSeleccionadas, tipoDescuento, valorDescuento);
    }

    /**
     * Renglones del ticket: el paquete a precio de lista, los extras, las mejoras y, si tocan, el
     * descuento por fecha y el descuento especial antes del total.
     */
    private void actualizarTicket(TotalCotizacion total) {
        if (lblTicketPaquete == null) return;
        PaqueteDTO paquete = comboPaquetes != null ? comboPaquetes.getValue() : null;
        lblTicketPaquete.setText(paquete != null ? paquete.getNombre() : "Paquete");
        lblTicketPaqueteImporte.setText(precioActual != null ? TablaPreciosPaquete.dinero(precioActual.precioLista()) : "—");

        boolean conDescuento = precioActual != null && precioActual.tieneDescuento();
        boxTicketDescuento.setVisible(conDescuento);
        boxTicketDescuento.setManaged(conDescuento);
        if (conDescuento) {
            lblTicketDescuento.setText("Descuento «" + precioActual.descuento() + "»");
            lblTicketDescuentoImporte.setText("−" + TablaPreciosPaquete.dinero(precioActual.montoDescuento()));
        }

        boolean conMejoras = !mejorasSeleccionadas.isEmpty();
        boxTicketMejoras.setVisible(conMejoras);
        boxTicketMejoras.setManaged(conMejoras);
        lblTicketMejoras.setText(TablaPreciosPaquete.dinero(MejorasCotizacion.subtotal(mejorasSeleccionadas)));

        boolean conEspecial = descuentoEspecialTipo != null;
        boxTicketDescuentoEspecial.setVisible(conEspecial);
        boxTicketDescuentoEspecial.setManaged(conEspecial);
        if (conEspecial) {
            String porcentaje = descuentoEspecialTipo == TipoDescuento.PORCENTAJE && descuentoEspecialValor != null
                ? " (" + DescripcionDescuento.valor(TipoDescuento.PORCENTAJE, descuentoEspecialValor) + ")" : "";
            lblTicketDescuentoEspecial.setText("Descuento especial «" + descuentoEspecialMotivo + "»" + porcentaje);
            lblTicketDescuentoEspecialImporte.setText("−" + TablaPreciosPaquete.dinero(total.descuentoEspecial()));
        }
        if (btnDescuentoEspecial != null) {
            btnDescuentoEspecial.setText(conEspecial ? "Cambiar descuento especial…" : "Descuento especial…");
        }
    }

    // ─── MODAL NUEVO CLIENTE ─────────────────────────────────────────────────
    @FXML
    private void abrirModalNuevoCliente() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass()
                    .getResource("/com/mycompany/presentacion/views/NuevoClienteModal.fxml"));
            loader.setControllerFactory(ViewSwitcher.getSpringContext()::getBean);

            Parent root = loader.load();
            NuevoClienteModalController modalController = loader.getController();

            Stage modalStage = new Stage();
            modalStage.initModality(Modality.APPLICATION_MODAL);
            modalStage.initStyle(StageStyle.UTILITY);
            com.mycompany.presentacion.utils.ModalHelper.mostrarModal(root, "Registrar Nuevo Cliente", modalStage);

            configurarComboClientes();

            // Asociamos automáticamente el cliente recién creado a la cotización (Flujo 2.2.5)
            ClienteDTO creado = modalController != null ? modalController.getClienteCreado() : null;
            if (creado != null && comboClientes != null) {
                ClienteDTO encontrado = comboClientes.getItems().stream()
                    .filter(c -> c.getId() != null && c.getId().equals(creado.getId()))
                    .findFirst()
                    .orElse(creado);
                comboClientes.setValue(encontrado);
            }

            // Continuamos el flujo hacia el paso 5 (agenda/turno)
            if (datePickerFecha != null) {
                datePickerFecha.requestFocus();
            }

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // ─── ACCIÓN DEL BOTÓN AÑADIR SERVICIO A LA COTIZACIÓN ─────────────────────
    private static String textoONull(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    private static Label etiqueta(String texto, String claseCss) {
        Label lbl = new Label(texto);
        lbl.getStyleClass().add(claseCss);
        return lbl;
    }

    @FXML
    private void abrirDialogoAgregarServicio() {
        // Solo los de categoría Extra: los incluidos y las comidas van dentro de los paquetes.
        List<ServicioDTO> todosLosServicios = consultarCatalogoUseCase.obtenerServiciosExtra();

        if (todosLosServicios.isEmpty()) {
            mostrarError("No hay servicios extra disponibles en el catálogo.");
            return;
        }

        // El Dialog devuelve el renglón a agregar: el servicio con su cantidad y datos de logística
        Dialog<DetalleCotizacionDTO> dialog = new Dialog<>();
        dialog.setTitle("Añadir Servicio Extra");

        ButtonType agregarButtonType = new ButtonType("Añadir Servicio Extra", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, agregarButtonType);

        // --- SECCIÓN 1: DATOS DEL COBRO ---
        // Con búsqueda, como el combo de clientes: el catálogo de extras es largo.
        SearchableComboBox<ServicioDTO> comboServicio =
                new SearchableComboBox<>(FXCollections.observableArrayList(todosLosServicios));
        comboServicio.setPromptText("Buscar servicio por nombre...");
        comboServicio.setConverter(new StringConverter<ServicioDTO>() {
            @Override
            public String toString(ServicioDTO s) {
                return s == null ? "" : s.getNombre();
            }
            @Override
            public ServicioDTO fromString(String string) { return null; }
        });
        // Un renglón por servicio (nombre y precio) y pocas filas visibles: si la lista no
        // cabe debajo del combo, JavaFX la sube y tapa el campo donde se escribe.
        comboServicio.setVisibleRowCount(8);
        comboServicio.setCellFactory(listView -> new ListCell<ServicioDTO>() {
            @Override
            protected void updateItem(ServicioDTO s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    Label lblNombre = new Label(s.getNombre());
                    lblNombre.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50; -fx-font-size: 13px;");
                    Label lblPrecio = new Label(String.format("$%,.2f", s.getPrecio()));
                    lblPrecio.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 12px;");
                    lblPrecio.setMinWidth(Region.USE_PREF_SIZE);
                    Region espacio = new Region();
                    HBox.setHgrow(espacio, Priority.ALWAYS);
                    HBox fila = new HBox(16, lblNombre, espacio, lblPrecio);
                    fila.setAlignment(Pos.CENTER_LEFT);
                    setGraphic(fila);
                    setText(null);
                }
            }
        });

        // La cantidad se escribe: hay servicios que se piden por pieza (20 bollos o más) y
        // otros que ya son un bloque (un pastel para 15 personas), así que no hay tope fijo.
        TextField txtCantidad = ModalHelper.campoTexto("1");
        txtCantidad.setText("1");
        int digitosCantidad = String.valueOf(ExtrasCotizacion.CANTIDAD_MAXIMA).length();
        txtCantidad.setTextFormatter(new TextFormatter<>(change ->
            change.getControlNewText().matches("\\d{0," + digitosCantidad + "}") ? change : null));

        VBox campoServicio = ModalHelper.campo("SERVICIO DEL CATÁLOGO *", comboServicio);
        HBox.setHgrow(campoServicio, Priority.ALWAYS);
        VBox campoCantidad = ModalHelper.campo("CANTIDAD *", txtCantidad);
        campoCantidad.setMinWidth(110);
        campoCantidad.setPrefWidth(110);
        HBox filaServicio = new HBox(12, campoServicio, campoCantidad);

        // Descripción del servicio elegido: el nombre no siempre dice qué incluye, y así
        // se ve antes de agregarlo si es el servicio correcto.
        Label lblDescripcion = new Label("Seleccione un servicio para ver su descripción.");
        lblDescripcion.setWrapText(true);
        lblDescripcion.setMinHeight(Region.USE_PREF_SIZE);
        lblDescripcion.getStyleClass().addAll("descripcion-servicio-texto", "descripcion-servicio-vacia");
        VBox cajaDescripcion = new VBox(3, etiqueta("DESCRIPCIÓN DEL SERVICIO", "label-pequeno"), lblDescripcion);
        cajaDescripcion.getStyleClass().add("descripcion-servicio");

        // Resumen del cobro: precio unitario y total según la cantidad
        Label lblPrecioUnitario = etiqueta("—", "resumen-cobro-valor");
        Label lblTotalTitulo = etiqueta("TOTAL", "label-pequeno");
        Label lblTotal = etiqueta("$0.00", "resumen-cobro-total");
        VBox bloquePrecio = new VBox(2, etiqueta("PRECIO UNITARIO", "label-pequeno"), lblPrecioUnitario);
        VBox bloqueTotal = new VBox(2, lblTotalTitulo, lblTotal);
        bloqueTotal.setAlignment(Pos.CENTER_RIGHT);
        Region espacioResumen = new Region();
        HBox.setHgrow(espacioResumen, Priority.ALWAYS);
        HBox resumenCobro = new HBox(bloquePrecio, espacioResumen, bloqueTotal);
        resumenCobro.setAlignment(Pos.CENTER_LEFT);
        resumenCobro.getStyleClass().add("resumen-cobro");

        VBox seccionCobro = new VBox(10, etiqueta("DATOS DEL COBRO", "titulo-seccion"), filaServicio,
                cajaDescripcion, resumenCobro);

        // --- SECCIÓN 2: DETALLES OPERATIVOS (LOGÍSTICA) ---
        TextField txtEspecificaciones = ModalHelper.campoTexto("Ej. Colores, temática...");
        TextField txtDesglose = ModalHelper.campoTexto("Opcional");
        TextField txtUbicacion = ModalHelper.campoTexto("Ej. Junto a la pista");
        TextField txtResponsable = ModalHelper.campoTexto("Opcional");

        ComboBox<LocalTime> comboHora = new ComboBox<>();
        ComboHoras.configurarLlegada(comboHora);
        comboHora.setMaxWidth(Double.MAX_VALUE);

        // Dos columnas del mismo ancho; las especificaciones ocupan la fila completa
        GridPane gridLogistica = new GridPane();
        gridLogistica.setHgap(12);
        gridLogistica.setVgap(10);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints mitad = new ColumnConstraints();
            mitad.setPercentWidth(50);
            mitad.setHgrow(Priority.ALWAYS);
            gridLogistica.getColumnConstraints().add(mitad);
        }
        gridLogistica.add(ModalHelper.campo("ESPECIFICACIONES / TEMÁTICA", txtEspecificaciones), 0, 0, 2, 1);
        gridLogistica.add(ModalHelper.campo("DESGLOSE O VARIEDADES", txtDesglose), 0, 1);
        gridLogistica.add(ModalHelper.campo("UBICACIÓN EN SALÓN", txtUbicacion), 1, 1);
        gridLogistica.add(ModalHelper.campo("HORA DE ENTREGA / INICIO", comboHora), 0, 2);
        gridLogistica.add(ModalHelper.campo("RESPONSABLE ASIGNADO", txtResponsable), 1, 2);

        VBox seccionLogistica = new VBox(10, etiqueta("DETALLES OPERATIVOS (LOGÍSTICA)", "titulo-seccion"), gridLogistica);

        // Espaciado compacto para que quepa en pantallas de 1280x720
        VBox contenido = new VBox(14,
                ModalHelper.encabezado("Añadir Servicio Extra",
                        "Seleccione un servicio del catálogo y capture los detalles para logística."),
                seccionCobro, new Separator(), seccionLogistica);
        contenido.setPrefWidth(520);
        dialog.getDialogPane().setContent(contenido);
        ModalHelper.aplicarEstilo(dialog, btnAnadirServicio.getScene().getWindow());

        Button agregarBtn = (Button) dialog.getDialogPane().lookupButton(agregarButtonType);
        agregarBtn.setDisable(true); // Bloqueado hasta que seleccione un servicio

        // --- LÓGICA DE ACTUALIZACIÓN DE PRECIOS Y DESCRIPCIÓN ---
        java.util.function.IntSupplier cantidadCapturada = () -> {
            String texto = txtCantidad.getText();
            return texto == null || texto.isBlank() ? 0 : Integer.parseInt(texto);
        };
        Runnable actualizarResumen = () -> {
            ServicioDTO s = comboServicio.getValue();
            int cant = cantidadCapturada.getAsInt();
            lblTotalTitulo.setText(cant > 1 ? "TOTAL (" + cant + " UNIDADES)" : "TOTAL");
            if (s != null) {
                lblPrecioUnitario.setText(String.format("$%,.2f", s.getPrecio()));
                lblTotal.setText(String.format("$%,.2f", s.getPrecio() * cant));
            } else {
                lblPrecioUnitario.setText("—");
                lblTotal.setText("$0.00");
            }
            agregarBtn.setDisable(s == null || cant < 1);
        };
        comboServicio.valueProperty().addListener((obs, old, s) -> {
            boolean sinDescripcion = s == null || s.getDescripcion() == null || s.getDescripcion().isBlank();
            lblDescripcion.setText(s == null ? "Seleccione un servicio para ver su descripción."
                    : sinDescripcion ? "Este servicio no tiene descripción en el catálogo."
                    : s.getDescripcion().trim());
            if (sinDescripcion) {
                if (!lblDescripcion.getStyleClass().contains("descripcion-servicio-vacia")) {
                    lblDescripcion.getStyleClass().add("descripcion-servicio-vacia");
                }
            } else {
                lblDescripcion.getStyleClass().remove("descripcion-servicio-vacia");
            }
            actualizarResumen.run();
            // La descripción puede ocupar más renglones: el diálogo se ajusta a ella.
            Platform.runLater(() -> dialog.getDialogPane().getScene().getWindow().sizeToScene());
        });
        txtCantidad.textProperty().addListener((obs, old, newVal) -> actualizarResumen.run());

        // --- CONVERTIR RESULTADO: un renglón con la cantidad capturada ---
        dialog.setResultConverter(dialogButton -> {
            ServicioDTO s = comboServicio.getValue();
            int cant = cantidadCapturada.getAsInt();
            if (dialogButton != agregarButtonType || s == null || cant < 1) {
                return null;
            }
            // Los datos operativos se guardan en el detalle de la cotización; al
            // confirmar el evento pasan a su bitácora de logística.
            DetalleCotizacionDTO renglon = new DetalleCotizacionDTO();
            renglon.setServicioId(s.getId());
            renglon.setNombreServicio(s.getNombre());
            renglon.setPrecioUnitario(s.getPrecio());
            renglon.setCantidad(cant);
            renglon.setSubtotal(s.getPrecio() * cant);
            renglon.setEspecificacionesCliente(textoONull(txtEspecificaciones.getText()));
            renglon.setDesgloseOpciones(textoONull(txtDesglose.getText()));
            renglon.setUbicacionMontaje(textoONull(txtUbicacion.getText()));
            renglon.setHoraSugerida(comboHora.getValue());
            return renglon;
        });

        // --- APLICAR RESULTADO A LA LISTA PRINCIPAL ---
        // Si ya había un renglón igual (mismo servicio y mismos datos), se le suma la cantidad.
        dialog.showAndWait().ifPresent(renglon -> {
            List<DetalleCotizacionDTO> todos = new ArrayList<>(extrasSeleccionados);
            todos.add(renglon);
            extrasSeleccionados.setAll(ExtrasCotizacion.juntarIguales(todos));
            actualizarTotalEstimado();
        });
    }
    
    /**
     * Pide el monto del anticipo con el que se confirma la cotización.
     *
     * @param minimo   anticipo mínimo para confirmar.
     * @param sugerido monto con el que se llena el campo (lo que falta para el mínimo).
     * @return el texto capturado, o vacío si se cancela.
     */
    private java.util.Optional<String> pedirMontoAnticipo(double minimo, double sugerido) {
        TextField txtMonto = ModalHelper.campoTexto("0.00");
        txtMonto.setText(String.format(java.util.Locale.ROOT, "%.2f", sugerido));

        Dialog<String> dialogo = new Dialog<>();
        dialogo.setTitle("Confirmar Cotización");
        ButtonType continuarButtonType = new ButtonType("Continuar", ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, continuarButtonType);

        VBox contenido = new VBox(18,
                ModalHelper.encabezado("Confirmar Cotización",
                        String.format("Se requiere un anticipo mínimo de $%,.2f para confirmar y bloquear la fecha.", minimo)),
                ModalHelper.campo("MONTO A PAGAR ($) *", txtMonto));
        contenido.setPrefWidth(400);
        dialogo.getDialogPane().setContent(contenido);
        ModalHelper.aplicarEstilo(dialogo, btnConfirmarCotizacion.getScene().getWindow());
        dialogo.setResultConverter(boton -> boton == continuarButtonType ? txtMonto.getText() : null);
        dialogo.setOnShown(e -> Platform.runLater(() -> {
            txtMonto.requestFocus();
            txtMonto.selectAll();
        }));
        return dialogo.showAndWait();
    }

    /** Pregunta con qué método se recibe el pago; devuelve null si se cancela. */
    private MetodoPago pedirMetodoPago() {
        ComboBox<MetodoPago> comboMetodo = new ComboBox<>(FXCollections.observableArrayList(MetodoPago.values()));
        comboMetodo.setValue(MetodoPago.EFECTIVO);

        Dialog<MetodoPago> dialogo = new Dialog<>();
        dialogo.setTitle("Método de pago");
        ButtonType aceptarButtonType = new ButtonType("Aceptar", ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, aceptarButtonType);

        VBox contenido = new VBox(18,
                ModalHelper.encabezado("Método de pago", "¿Cómo se recibe el pago?"),
                ModalHelper.campo("MÉTODO DE PAGO", comboMetodo));
        contenido.setPrefWidth(360);
        dialogo.getDialogPane().setContent(contenido);
        ModalHelper.aplicarEstilo(dialogo, btnConfirmarCotizacion.getScene().getWindow());
        dialogo.setResultConverter(boton -> boton == aceptarButtonType ? comboMetodo.getValue() : null);
        return dialogo.showAndWait().orElse(null);
    }

    @FXML
    private void registrarAbonoCotizacion() {
        if (!isModoEdicion() || getCotizacionEnEdicionId() == null) {
            mostrarError("Primero debe guardar la cotización como borrador.");
            return;
        }
        try {
            double monto = Double.parseDouble(txtAbono.getText().trim());
            double pagadoActual = registrarAnticipoUseCase.obtenerTotalAbonado(getCotizacionEnEdicionId());
            double minimo = registrarAnticipoUseCase.obtenerAnticipoMinimo(getCotizacionEnEdicionId());
            if (pagadoActual < minimo && (pagadoActual + monto) < minimo) {
                mostrarError(String.format("El pago acumulado no alcanza el anticipo mínimo de $%,.2f.", minimo));
                return;
            }
            MetodoPago metodo = comboMetodoPago != null && comboMetodoPago.getValue() != null
                ? comboMetodoPago.getValue() : MetodoPago.EFECTIVO;
            registrarAnticipoUseCase.registrarAnticipo(getCotizacionEnEdicionId(), monto, metodo);
            txtAbono.setText("");
            
            actualizarPagosUI();
            imprimirComprobante(getCotizacionEnEdicionId());
            
            Alert ok = new Alert(Alert.AlertType.INFORMATION, "Abono registrado correctamente.");
            ok.showAndWait();
        } catch(NumberFormatException e) {
            mostrarError("Monto inválido.");
        } catch(Exception e) {
            mostrarError(e.getMessage());
        }
    }
    /**
     * Fix #3 — Fuente de verdad corregida para actualizarPagosUI.
     * Antes: parseaba el texto de lblTotalEstimado con Double.parseDouble(),
     *        lo que crasheaba con NumberFormatException si el label tenía
     *        un valor vacío, "$null" o formato decimal local incompatible.
     * Ahora: obtiene el total directamente desde la BD via listarCotizacionesUseCase,
     *        garantizando que el dato siempre es un double válido.
     *
     * Fix #7 — Usa isModoEdicion() y getCotizacionEnEdicionId() del contexto.
     */
    private void actualizarPagosUI() {
        if (!isModoEdicion() || getCotizacionEnEdicionId() == null || panelPagos == null) {
            if (panelPagos != null) { panelPagos.setVisible(false); panelPagos.setManaged(false); }
            return;
        }
        panelPagos.setVisible(true);
        panelPagos.setManaged(true);

        try {
            // Fix #3: obtener el total desde BD, NO desde el texto del Label
            CotizacionDTO cot = listarCotizacionesUseCase.obtenerPorId(getCotizacionEnEdicionId());
            double pagado  = registrarAnticipoUseCase.obtenerTotalAbonado(getCotizacionEnEdicionId());
            // Incluye los cargos extra del evento: es el mismo saldo que limita los abonos.
            double restante = registrarAnticipoUseCase.obtenerSaldoPendiente(getCotizacionEnEdicionId());

            // Un abono puede cambiar el estado (BORRADOR -> VIGENTE): se refleja en
            // el contexto y en las acciones disponibles.
            if (cot != null) {
                cotizacionContext.setEstadoEdicionActual(cot.getEstado());
                actualizarAccionesPorEstado(cot);
            }

            lblPagado.setText(String.format("Pagado: $%,.2f", pagado));
            lblRestante.setText(String.format("Restante: $%,.2f", restante));
        } catch (Exception e) {
            // Degradación elegante: mostrar N/A sin crashear
            if (lblPagado   != null) lblPagado.setText("Pagado: N/A");
            if (lblRestante != null) lblRestante.setText("Restante: N/A");
        }
    }

    /** Vuelve a generar el comprobante (por si se canceló el guardado al registrar el pago). */
    @FXML
    private void generarComprobante() {
        if (!isModoEdicion() || getCotizacionEnEdicionId() == null) {
            mostrarError("Seleccione una cotización.");
            return;
        }
        if (registrarAnticipoUseCase.obtenerTotalAbonado(getCotizacionEnEdicionId()) <= 0) {
            mostrarError("La cotización todavía no tiene pagos registrados.");
            return;
        }
        imprimirComprobante(getCotizacionEnEdicionId());
    }

    private void imprimirComprobante(Long id) {
        File destino = DialogoGuardarPdf.elegir(btnConfirmarCotizacion.getScene().getWindow(),
                "Guardar comprobante PDF", generarComprobanteUseCase.nombreArchivo(id));
        if (destino == null) return;
        
        try {
            byte[] pdf = generarComprobanteUseCase.generarComprobante(id);
            try (FileOutputStream fos = new FileOutputStream(destino)) {
                fos.write(pdf);
            }
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(destino);
        } catch (Exception ex) {
            mostrarError("No se pudo generar el comprobante PDF.");
        }
    }
    
    @FXML
    private void generarContratoEnEdicion() {
        if (!isModoEdicion() || getCotizacionEnEdicionId() == null) {
            mostrarError("Seleccione una cotización guardada para generar el contrato.");
            return;
        }

        Long id = getCotizacionEnEdicionId();
        File destino = DialogoGuardarPdf.elegir(btnConfirmarCotizacion.getScene().getWindow(),
                "Guardar contrato PDF", generarContratoUseCase.nombreArchivo(id));
        if (destino == null) return;

        Espera.ejecutar(btnConfirmarCotizacion, "Generando el contrato…", () -> {
            byte[] pdf = generarContratoUseCase.generarContrato(id);
            try (FileOutputStream fos = new FileOutputStream(destino)) {
                fos.write(pdf);
            }
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(destino);
            return null;
        }, sinResultado -> { }, error -> mostrarError("No se pudo generar el contrato PDF."));
    }
    
    
}