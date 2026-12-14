package com.mycompany.presentacion.controllers;

import com.example.negocio.estadoCuenta.usecase.ConsultarCobranzaUseCase;
import com.example.negocio.estadoCuenta.usecase.ConsultarEstadoCuentaUseCase;
import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.CargoExtraDTO;
import com.mycompany.common.dtos.CobranzaEventoDTO;
import com.mycompany.common.dtos.CobranzaEventoDTO.EstadoCobro;
import com.mycompany.common.dtos.EstadoCuentaDTO;
import com.mycompany.common.dtos.PagoDTO;
import com.mycompany.common.dtos.MejoraServicioDTO;
import com.mycompany.common.dtos.ServicioExtraDTO;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.presentacion.config.RegistroErrores;
import com.mycompany.presentacion.utils.Espera;
import com.mycompany.presentacion.utils.ViewSwitcher;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;

import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

@Controller
@RequiredArgsConstructor
public class EstadoCuentaController {

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");
    /** Alto mínimo de un día del calendario, aunque no tenga eventos. */
    private static final double ALTO_MINIMO_DIA = 70;
    private static final DateTimeFormatter DIA_MES_ANIO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ConsultarEstadoCuentaUseCase consultarEstadoCuentaUseCase;
    private final ConsultarCobranzaUseCase consultarCobranzaUseCase;

    // Pestañas
    @FXML private VBox raiz;
    @FXML private Label lblAyuda;
    @FXML private ToggleGroup grupoVista;
    @FXML private ToggleButton btnVistaCalendario;
    @FXML private ToggleButton btnVistaFechas;
    @FXML private ToggleButton btnVistaCliente;
    @FXML private VBox vistaCalendario;
    @FXML private VBox vistaFechas;
    @FXML private HBox vistaCliente;

    // Calendario
    @FXML private ScrollPane scrollCalendario;
    @FXML private GridPane gridCalendario;
    @FXML private Label lblMesAnio;
    @FXML private Label lblPorCobrarMes;
    @FXML private Label lblVencidoMes;

    // Por fechas
    @FXML private DatePicker dpDesde;
    @FXML private DatePicker dpHasta;
    @FXML private CheckBox chkSoloConSaldo;
    @FXML private Label lblPorCobrarRango;
    @FXML private Label lblVencidoRango;
    @FXML private TableView<CobranzaEventoDTO> tablaRango;
    @FXML private TableColumn<CobranzaEventoDTO, LocalDate> colFecha;
    @FXML private TableColumn<CobranzaEventoDTO, String> colTurno;
    @FXML private TableColumn<CobranzaEventoDTO, String> colFolio;
    @FXML private TableColumn<CobranzaEventoDTO, String> colCliente;
    @FXML private TableColumn<CobranzaEventoDTO, String> colFestejado;
    @FXML private TableColumn<CobranzaEventoDTO, Double> colTotal;
    @FXML private TableColumn<CobranzaEventoDTO, Double> colPagado;
    @FXML private TableColumn<CobranzaEventoDTO, Double> colSaldo;
    @FXML private TableColumn<CobranzaEventoDTO, LocalDate> colLimite;
    @FXML private TableColumn<CobranzaEventoDTO, EstadoCobro> colEstadoCobro;

    @FXML private TextField txtBuscar;
    @FXML private ListView<Evento> listaEventos;
    @FXML private VBox panelDetalle;

    // Etiquetas Resumen
    @FXML private Label lblFolio;
    @FXML private Label lblCliente;
    @FXML private Label lblFecha;
    @FXML private Label lblEstado;

    // Listas
    @FXML private ListView<String> listaPresupuesto;
    @FXML private ListView<String> listaCargos;
    @FXML private ListView<String> listaPagos;

    // Totales
    @FXML private Label lblGranTotal;
    @FXML private Label lblPagado;
    @FXML private Label lblSaldoPendiente;
    @FXML private Label lblNotaCancelado;
    @FXML private Button btnCargoExtra;

    private final ObservableList<Evento> eventosMaster = FXCollections.observableArrayList();
    private EstadoCuentaDTO estadoCuentaActual;
    private YearMonth mesActual = YearMonth.now();

    @FXML
    public void initialize() {
        panelDetalle.setVisible(false);
        configurarListaEventos();
        cargarEventos();

        mesActual = YearMonth.now();
        configurarTablaRango();
        dpDesde.setValue(mesActual.atDay(1));
        dpHasta.setValue(mesActual.atEndOfMonth());
        configurarPestanas();
        btnVistaCalendario.setSelected(true);
    }

    // ===================================================================
    // Pestañas
    // ===================================================================

    private void configurarPestanas() {
        grupoVista.selectedToggleProperty().addListener((obs, antes, ahora) -> {
            if (ahora == null) {
                antes.setSelected(true); // siempre queda una pestaña elegida
                return;
            }
            mostrarVista(ahora);
        });
    }

    private void mostrarVista(Toggle pestana) {
        mostrar(vistaCalendario, pestana == btnVistaCalendario);
        mostrar(vistaFechas, pestana == btnVistaFechas);
        mostrar(vistaCliente, pestana == btnVistaCliente);
        if (pestana == btnVistaCalendario) {
            lblAyuda.setText("Lo que debe cada evento. Se liquida " + ConsultarCobranzaUseCase.DIAS_PARA_LIQUIDAR
                    + " días antes del evento.");
            renderizarMes(); // se recarga: pudo cambiar algo en las otras pestañas
        } else if (pestana == btnVistaFechas) {
            lblAyuda.setText("Eventos de un periodo con lo que deben.");
            buscarRango();
        } else {
            lblAyuda.setText("Busca un evento por folio o cliente para ver sus pagos y cargos.");
        }
    }

    private static void mostrar(Node vista, boolean visible) {
        vista.setVisible(visible);
        vista.setManaged(visible);
    }

    /** Abre el desglose de un evento en la pestaña Por cliente. */
    private void abrirDesglose(Long eventoId) {
        txtBuscar.clear(); // vuelve a mostrar todos los eventos en la lista
        btnVistaCliente.setSelected(true);
        Evento enLista = eventosMaster.stream()
                .filter(e -> e.getId().equals(eventoId))
                .findFirst().orElse(null);
        if (enLista != null) {
            listaEventos.getSelectionModel().select(enLista);
            listaEventos.scrollTo(enLista);
        } else {
            listaEventos.getSelectionModel().clearSelection();
            cargarEstadoCuenta(eventoId);
        }
    }

    // ===================================================================
    // Calendario de cobranza
    // ===================================================================

    @FXML
    private void mesAnterior() {
        mesActual = mesActual.minusMonths(1);
        renderizarMes();
    }

    @FXML
    private void mesSiguiente() {
        mesActual = mesActual.plusMonths(1);
        renderizarMes();
    }

    @FXML
    private void irAHoy() {
        mesActual = YearMonth.now();
        renderizarMes();
    }

    private void renderizarMes() {
        String nombreMes = mesActual.getMonth().getDisplayName(TextStyle.FULL, new Locale("es", "MX"));
        lblMesAnio.setText(nombreMes.substring(0, 1).toUpperCase() + nombreMes.substring(1) + " " + mesActual.getYear());

        final YearMonth mes = mesActual;
        Espera.ejecutarEnZona(vistaCalendario, "Cargando cobranza…",
                () -> consultarCobranzaUseCase.porRango(mes.atDay(1), mes.atEndOfMonth()),
                eventos -> {
                    if (mes.equals(mesActual)) { // si ya se cambió de mes, esta respuesta llegó tarde
                        poblarCalendario(mes, eventos);
                    }
                },
                error -> RegistroErrores.avisar("No se pudo cargar el calendario de cobranza", error));
    }

    private void poblarCalendario(YearMonth mes, List<CobranzaEventoDTO> eventos) {
        gridCalendario.getChildren().clear();
        gridCalendario.getRowConstraints().clear();

        int col = mes.atDay(1).getDayOfWeek().getValue() - 1;
        int fila = 0;
        for (int dia = 1; dia <= mes.lengthOfMonth(); dia++) {
            LocalDate fecha = mes.atDay(dia);
            List<CobranzaEventoDTO> delDia = eventos.stream().filter(e -> fecha.equals(e.getFecha())).toList();
            gridCalendario.add(crearCelda(fecha, delDia), col, fila);
            if (++col > 6) {
                col = 0;
                fila++;
            }
        }
        int semanas = col == 0 ? fila : fila + 1;
        for (int i = 0; i < semanas; i++) {
            RowConstraints rc = new RowConstraints();
            rc.setVgrow(Priority.ALWAYS);
            rc.setFillHeight(true);
            gridCalendario.getRowConstraints().add(rc);
        }

        scrollCalendario.setVvalue(0);

        Totales t = Totales.de(eventos);
        lblPorCobrarMes.setText(t.porCobrar() > 0
                ? String.format("Por cobrar en el mes: $%,.2f (%d %s)", t.porCobrar(), t.eventosConSaldo(),
                        t.eventosConSaldo() == 1 ? "evento" : "eventos")
                : "Nada por cobrar en el mes");
        lblVencidoMes.setText(t.vencido() > 0 ? String.format("Vencido: $%,.2f", t.vencido()) : "");
    }

    private VBox crearCelda(LocalDate fecha, List<CobranzaEventoDTO> eventos) {
        Label numero = new Label(String.valueOf(fecha.getDayOfMonth()));
        numero.getStyleClass().add("numero-dia");

        // Nunca más chica que su contenido: si el mes no cabe, el calendario se desplaza
        // en lugar de encimar o cortar los eventos de un día.
        VBox celda = new VBox(4, numero) {
            @Override
            protected double computeMinHeight(double ancho) {
                return Math.max(ALTO_MINIMO_DIA, computePrefHeight(ancho));
            }
        };
        celda.getStyleClass().add("celda-cobro");
        if (fecha.equals(LocalDate.now())) {
            celda.getStyleClass().add("celda-cobro-hoy");
        }
        for (CobranzaEventoDTO e : eventos) {
            celda.getChildren().add(crearRenglonEvento(e));
        }
        celda.setMaxWidth(Double.MAX_VALUE);
        celda.setMaxHeight(Double.MAX_VALUE);
        GridPane.setHgrow(celda, Priority.ALWAYS);
        GridPane.setVgrow(celda, Priority.ALWAYS);
        return celda;
    }

    /** Un evento dentro del día: turno y cliente, y cuánto debe, con el color de su cobro. */
    private VBox crearRenglonEvento(CobranzaEventoDTO e) {
        Label titulo = new Label(turnoCorto(e.getTurno()) + " · " + valor(e.getClienteNombre(), "Sin cliente"));
        titulo.getStyleClass().add("chip-cobro-titulo");
        titulo.setMinWidth(0);

        // El monto nunca se recorta; si no cabe, se recorta la fecha límite (está en el globo).
        Label monto = new Label(textoCobro(e));
        monto.getStyleClass().add("chip-cobro-monto");
        monto.setMinWidth(Region.USE_PREF_SIZE);
        HBox lineaMonto = new HBox(4, monto);
        lineaMonto.setAlignment(Pos.BASELINE_LEFT);
        if (e.getEstadoCobro() == EstadoCobro.EN_PLAZO && e.getFechaLimitePago() != null) {
            Label limite = new Label("· " + e.getFechaLimitePago().format(DIA_MES));
            limite.getStyleClass().add("chip-cobro-limite");
            limite.setMinWidth(0);
            lineaMonto.getChildren().add(limite);
        }

        VBox chip = new VBox(1, titulo, lineaMonto);
        chip.getStyleClass().addAll("chip-cobro", claseCobro(e.getEstadoCobro()));
        chip.setMaxWidth(Double.MAX_VALUE);
        chip.setOnMouseClicked(ev -> abrirDesglose(e.getEventoId()));

        Tooltip tip = new Tooltip(String.format(
                "%s · %s%nFestejado: %s%nTotal: $%,.2f%nPagado: $%,.2f%nSaldo: $%,.2f%nLiquidar antes del %s",
                valor(e.getFolioCotizacion(), "Sin folio"), valor(e.getClienteNombre(), "Sin cliente"),
                valor(e.getNombreFestejado(), "—"),
                e.getGranTotal(), e.getTotalPagado(), e.getSaldoPendiente(),
                e.getFechaLimitePago() != null ? e.getFechaLimitePago().format(DIA_MES_ANIO) : "—"));
        Tooltip.install(chip, tip);
        return chip;
    }

    private static String textoCobro(CobranzaEventoDTO e) {
        return switch (e.getEstadoCobro()) {
            case PAGADO -> "Pagado ✓";
            case EN_PLAZO -> String.format("Debe $%,.0f", e.getSaldoPendiente());
            case VENCIDO -> String.format("Vencido: $%,.0f", e.getSaldoPendiente());
        };
    }

    private static String claseCobro(EstadoCobro estado) {
        return switch (estado) {
            case PAGADO -> "chip-cobro-pagado";
            case EN_PLAZO -> "chip-cobro-en-plazo";
            case VENCIDO -> "chip-cobro-vencido";
        };
    }

    private static String nombreCobro(EstadoCobro estado) {
        return switch (estado) {
            case PAGADO -> "Pagado";
            case EN_PLAZO -> "En plazo";
            case VENCIDO -> "Vencido";
        };
    }

    private static String turnoCorto(String turno) {
        if ("MATUTINO".equals(turno)) return "Mat";
        if ("VESPERTINO".equals(turno)) return "Vesp";
        return "—";
    }

    private static String valor(String texto, String siVacio) {
        return texto == null || texto.isBlank() ? siVacio : texto;
    }

    /** Suma de lo que se debe en una lista de eventos. */
    private record Totales(double porCobrar, double vencido, int eventosConSaldo) {
        static Totales de(List<CobranzaEventoDTO> eventos) {
            double porCobrar = 0;
            double vencido = 0;
            int conSaldo = 0;
            for (CobranzaEventoDTO e : eventos) {
                if (e.getEstadoCobro() == EstadoCobro.PAGADO) continue;
                porCobrar += e.getSaldoPendiente();
                conSaldo++;
                if (e.getEstadoCobro() == EstadoCobro.VENCIDO) vencido += e.getSaldoPendiente();
            }
            return new Totales(porCobrar, vencido, conSaldo);
        }
    }

    // ===================================================================
    // Por rango de fechas
    // ===================================================================

    private void configurarTablaRango() {
        tablaRango.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tablaRango.setPlaceholder(new Label("No hay eventos en esas fechas."));
        tablaRango.setRowFactory(tv -> {
            TableRow<CobranzaEventoDTO> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !fila.isEmpty()) {
                    abrirDesglose(fila.getItem().getEventoId());
                }
            });
            return fila;
        });

        colFecha.setCellValueFactory(new PropertyValueFactory<>("fecha"));
        colFecha.setCellFactory(c -> celda(f -> f.format(DIA_MES_ANIO)));
        colTurno.setCellValueFactory(new PropertyValueFactory<>("turno"));
        colTurno.setCellFactory(c -> celda(t -> t.charAt(0) + t.substring(1).toLowerCase()));
        colFolio.setCellValueFactory(new PropertyValueFactory<>("folioCotizacion"));
        colCliente.setCellValueFactory(new PropertyValueFactory<>("clienteNombre"));
        colFestejado.setCellValueFactory(new PropertyValueFactory<>("nombreFestejado"));
        colTotal.setCellValueFactory(new PropertyValueFactory<>("granTotal"));
        colTotal.setCellFactory(c -> celda(v -> String.format("$%,.2f", v)));
        colPagado.setCellValueFactory(new PropertyValueFactory<>("totalPagado"));
        colPagado.setCellFactory(c -> celda(v -> String.format("$%,.2f", v)));
        colSaldo.setCellValueFactory(new PropertyValueFactory<>("saldoPendiente"));
        colSaldo.setCellFactory(c -> celda(v -> String.format("$%,.2f", v)));
        colLimite.setCellValueFactory(new PropertyValueFactory<>("fechaLimitePago"));
        colLimite.setCellFactory(c -> celda(f -> f.format(DIA_MES_ANIO)));
        colEstadoCobro.setCellValueFactory(new PropertyValueFactory<>("estadoCobro"));
        colEstadoCobro.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(EstadoCobro estado, boolean vacio) {
                super.updateItem(estado, vacio);
                getStyleClass().removeAll("texto-cobro-pagado", "texto-cobro-en-plazo", "texto-cobro-vencido");
                if (vacio || estado == null) {
                    setText(null);
                } else {
                    setText(nombreCobro(estado));
                    getStyleClass().add(claseCobro(estado).replace("chip-", "texto-"));
                }
            }
        });
    }

    /** Celda de tabla que muestra su valor con el formato dado (vacía si no hay valor). */
    private static <T> TableCell<CobranzaEventoDTO, T> celda(Function<T, String> formato) {
        return new TableCell<>() {
            @Override
            protected void updateItem(T valor, boolean vacio) {
                super.updateItem(valor, vacio);
                setText(vacio || valor == null ? null : formato.apply(valor));
            }
        };
    }

    @FXML
    private void buscarRango() {
        LocalDate desde = dpDesde.getValue();
        LocalDate hasta = dpHasta.getValue();
        if (desde == null || hasta == null) {
            mostrarAlerta("Fechas incompletas", "Indica la fecha inicial y la final.");
            return;
        }
        if (hasta.isBefore(desde)) {
            mostrarAlerta("Fechas al revés", "La fecha final no puede ser anterior a la inicial.");
            return;
        }
        boolean soloConSaldo = chkSoloConSaldo.isSelected();
        Espera.ejecutarEnZona(vistaFechas, "Buscando eventos…",
                () -> consultarCobranzaUseCase.porRango(desde, hasta),
                eventos -> {
                    List<CobranzaEventoDTO> mostrados = soloConSaldo
                            ? eventos.stream().filter(e -> e.getEstadoCobro() != EstadoCobro.PAGADO).toList()
                            : eventos;
                    tablaRango.setItems(FXCollections.observableArrayList(mostrados));
                    Totales t = Totales.de(eventos);
                    lblPorCobrarRango.setText(String.format("Por cobrar: $%,.2f (%d %s)", t.porCobrar(),
                            t.eventosConSaldo(), t.eventosConSaldo() == 1 ? "evento" : "eventos"));
                    lblVencidoRango.setText(t.vencido() > 0 ? String.format("Vencido: $%,.2f", t.vencido()) : "");
                },
                error -> RegistroErrores.avisar("No se pudieron buscar los eventos", error));
    }

    private void cargarEventos() {
        List<Evento> eventos = consultarEstadoCuentaUseCase.obtenerEventosCobranza();
        eventosMaster.clear();
        eventosMaster.addAll(eventos);

        txtBuscar.textProperty().addListener((obs, old, val) -> {
            if (val == null || val.isEmpty()) {
                listaEventos.setItems(eventosMaster);
            } else {
                String lower = val.toLowerCase();
                ObservableList<Evento> filtrados = FXCollections.observableArrayList();
                for (Evento e : eventosMaster) {
                    boolean coincide = false;
                    if (e.getCotizacion() != null) {
                        if (e.getCotizacion().getFolio() != null && e.getCotizacion().getFolio().toLowerCase().contains(lower)) {
                            coincide = true;
                        }
                        if (e.getCotizacion().getCliente() != null && e.getCotizacion().getCliente().getNombre().toLowerCase().contains(lower)) {
                            coincide = true;
                        }
                    }
                    if (coincide) filtrados.add(e);
                }
                listaEventos.setItems(filtrados);
            }
        });
    }

    private void configurarListaEventos() {
        listaEventos.setItems(eventosMaster);
        listaEventos.setCellFactory(lv -> new ListCell<Evento>() {
            @Override
            protected void updateItem(Evento item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    String folio = item.getCotizacion() != null ? item.getCotizacion().getFolio() : "N/A";
                    String cliente = item.getCotizacion() != null && item.getCotizacion().getCliente() != null
                            ? item.getCotizacion().getCliente().getNombre() : "Sin Cliente";
                    String fecha = item.getFecha() != null ? item.getFecha().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) : "";

                    Label lbl1 = new Label(folio + " - " + cliente);
                    lbl1.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50; -fx-font-size: 13px;");
                    Label lbl2 = new Label("📅 " + fecha + "  [" + item.getEstado().name() + "]");
                    lbl2.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 11px;");
                    
                    VBox box = new VBox(4, lbl1, lbl2);
                    box.setPadding(new Insets(5));
                    setGraphic(box);
                }
            }
        });

        listaEventos.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                cargarEstadoCuenta(newVal.getId());
            } else {
                panelDetalle.setVisible(false);
            }
        });
    }

    public void cargarEstadoCuenta(Long eventoId) {
        try {
            estadoCuentaActual = consultarEstadoCuentaUseCase.generarEstadoCuenta(eventoId);
            mostrarDetalles(estadoCuentaActual);
            panelDetalle.setVisible(true);
        } catch (CotizacionException ex) {
            mostrarAlerta("Error", ex.getMessage());
        }
    }

    private void mostrarDetalles(EstadoCuentaDTO dto) {
        lblFolio.setText("Folio: " + dto.getFolioCotizacion());
        lblCliente.setText("Cliente: " + dto.getClienteNombre());
        lblFecha.setText("Fecha: " + dto.getFechaEventoFormateada());
        lblEstado.setText("Estado: " + dto.getEstadoEvento());

        // Presupuesto
        ObservableList<String> itemsPresupuesto = FXCollections.observableArrayList();
        // Como un ticket: el paquete a su precio de lista, los extras y al final el descuento.
        boolean conDescuento = dto.getDescuentoPaqueteMonto() > 0;
        itemsPresupuesto.add(String.format("Paquete Base (%s): $%,.2f", dto.getNombrePaqueteBase(),
            conDescuento ? dto.getPrecioListaPaquete() : dto.getPrecioPaqueteBase()));
        if (dto.getServiciosExtrasOriginales() != null) {
            for (ServicioExtraDTO s : dto.getServiciosExtrasOriginales()) {
                itemsPresupuesto.add(String.format("+ %d x %s ($%,.2f c/u): $%,.2f", s.getCantidad(), s.getNombre(), s.getPrecioUnitario(), s.getSubtotal()));
            }
        }
        if (dto.getMejoras() != null) {
            for (MejoraServicioDTO m : dto.getMejoras()) {
                itemsPresupuesto.add(String.format("+ Mejora: %s, en lugar de %s: $%,.2f",
                    m.getNombreMejora(), m.getNombreOriginal(), m.getPrecio()));
            }
        }
        if (conDescuento) {
            itemsPresupuesto.add(String.format("− Descuento «%s»: −$%,.2f",
                dto.getDescuentoPaqueteNombre(), dto.getDescuentoPaqueteMonto()));
        }
        if (dto.getDescuentoEspecialDescripcion() != null) {
            itemsPresupuesto.add(String.format("− Descuento especial «%s»: −$%,.2f",
                dto.getDescuentoEspecialDescripcion(), dto.getDescuentoEspecialMonto()));
        }
        listaPresupuesto.setItems(itemsPresupuesto);

        // Cargos Extras
        ObservableList<String> itemsCargos = FXCollections.observableArrayList();
        if (dto.getCargosExtras() != null && !dto.getCargosExtras().isEmpty()) {
            for (CargoExtraDTO c : dto.getCargosExtras()) {
                String f = c.getFechaHoraCargo() != null ? c.getFechaHoraCargo().format(DateTimeFormatter.ofPattern("dd/MM/yy HH:mm")) : "";
                itemsCargos.add(String.format("[%s] %s (x%d): $%,.2f", f, c.getDescripcion(), c.getCantidad(), c.getSubtotal()));
            }
        } else {
            itemsCargos.add("Sin cargos adicionales.");
        }
        listaCargos.setItems(itemsCargos);

        // Pagos
        ObservableList<String> itemsPagos = FXCollections.observableArrayList();
        if (dto.getPagosRealizados() != null && !dto.getPagosRealizados().isEmpty()) {
            for (PagoDTO p : dto.getPagosRealizados()) {
                String f = p.getFechaHora() != null ? p.getFechaHora().format(DateTimeFormatter.ofPattern("dd/MM/yy HH:mm")) : "";
                itemsPagos.add(String.format("[%s] %s (%s): $%,.2f", f, p.getFolioPago(), p.getTipo(), p.getCantidad()));
            }
        } else {
            itemsPagos.add("Aún no hay pagos registrados.");
        }
        listaPagos.setItems(itemsPagos);

        // Totales
        lblGranTotal.setText(String.format("$%,.2f", dto.getGranTotal()));
        lblPagado.setText(String.format("$%,.2f", dto.getTotalPagado()));
        lblSaldoPendiente.setText(String.format("$%,.2f", dto.getSaldoPendiente()));

        // Cancelado: el cliente pierde lo pagado y no se le cobra el resto ni cargos extra.
        boolean cancelado = dto.isCancelado();
        lblNotaCancelado.setText(cancelado
                ? String.format("Evento cancelado: el cliente pierde los $%,.2f que pagó y no se le cobra el resto.",
                        dto.getTotalPagado())
                : "");
        mostrar(lblNotaCancelado, cancelado);
        btnCargoExtra.setDisable(cancelado);
    }

    @FXML
    private void abrirModalCargoExtra() {
        if (estadoCuentaActual == null) return;
        
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/mycompany/presentacion/views/NuevoCargoExtraModal.fxml"));
            loader.setControllerFactory(ViewSwitcher.getSpringContext()::getBean);
            Parent root = loader.load();

            NuevoCargoExtraModalController controller = loader.getController();
            controller.setEventoId(estadoCuentaActual.getEventoId());

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            com.mycompany.presentacion.utils.ModalHelper.mostrarModal(root, "Registrar Cargo Extra", stage);

            if (controller.isCargoRegistrado()) {
                // Recargar el estado de cuenta
                cargarEstadoCuenta(estadoCuentaActual.getEventoId());
            }
        } catch (IOException e) {
            e.printStackTrace();
            mostrarAlerta("Error", "No se pudo abrir la ventana de cargos extras.");
        }
    }

    private void mostrarAlerta(String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }
}
