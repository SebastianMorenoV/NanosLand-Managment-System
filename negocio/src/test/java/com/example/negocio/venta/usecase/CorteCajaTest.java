package com.example.negocio.venta.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;

import com.example.negocio.exception.CotizacionException;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.mycompany.common.dtos.CorteCajaDTO;
import com.mycompany.common.dtos.DetalleVentaDTO;
import com.mycompany.common.dtos.VentaDTO;
import com.mycompany.persistencia.dominio.CorteCaja;
import com.mycompany.persistencia.dominio.Producto;
import com.mycompany.persistencia.dominio.Usuario;
import com.mycompany.persistencia.dominio.Venta;
import com.mycompany.persistencia.enums.MetodoPago;
import com.mycompany.persistencia.enums.RolUsuario;
import com.mycompany.persistencia.repository.CorteCajaRepository;
import com.mycompany.persistencia.repository.MovimientoInventarioRepository;
import com.mycompany.persistencia.repository.ProductoRepository;
import com.mycompany.persistencia.repository.UsuarioRepository;
import com.mycompany.persistencia.repository.VentaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CorteCajaTest {

    @Mock CorteCajaRepository corteRepository;
    @Mock VentaRepository ventaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock ProductoRepository productoRepository;
    @Mock MovimientoInventarioRepository movimientoRepository;

    CorteCajaUseCase caja;
    RegistrarVentaUseCase registrar;
    CancelarVentaUseCase cancelar;
    GenerarCorteCajaPdfUseCase pdf;

    /** La "base de datos" de las pruebas. */
    final List<CorteCaja> cortes = new ArrayList<>();
    final List<Venta> ventas = new ArrayList<>();

    Usuario dueno;
    Usuario admin;

    @BeforeEach
    void setUp() {
        caja = new CorteCajaUseCase(corteRepository, ventaRepository, usuarioRepository);
        InventarioProductosUseCase inventario =
            new InventarioProductosUseCase(productoRepository, movimientoRepository, usuarioRepository);
        registrar = new RegistrarVentaUseCase(ventaRepository, productoRepository, usuarioRepository, inventario, caja);
        cancelar = new CancelarVentaUseCase(ventaRepository, usuarioRepository, inventario);
        pdf = new GenerarCorteCajaPdfUseCase(caja);

        dueno = usuario(1L, "dueno@nanosland.com", RolUsuario.DUEÑO);
        admin = usuario(7L, "admin@nanosland.com", RolUsuario.ADMINISTRADOR);
        producto(1L, "Calcetín chico", 35);
        producto(2L, "Calcetín grande", 45);

        lenient().when(corteRepository.findFirstByCierreIsNullOrderByAperturaDesc()).thenAnswer(i ->
            cortes.stream().filter(CorteCaja::isAbierta).findFirst());
        lenient().when(corteRepository.existsByFecha(any())).thenAnswer(i ->
            cortes.stream().anyMatch(c -> c.getFecha().equals(i.getArgument(0))));
        lenient().when(corteRepository.save(any())).thenAnswer(i -> {
            CorteCaja corte = i.getArgument(0);
            if (corte.getId() == null) {
                corte.setId((long) cortes.size() + 1);
                cortes.add(corte);
            }
            return corte;
        });
        lenient().when(corteRepository.findById(anyLong())).thenAnswer(i ->
            cortes.stream().filter(c -> c.getId().equals(i.getArgument(0))).findFirst());
        lenient().when(corteRepository.findEntre(any(), any())).thenAnswer(i -> cortes.stream()
            .filter(c -> !c.getFecha().isBefore(i.getArgument(0)) && !c.getFecha().isAfter(i.getArgument(1)))
            .collect(Collectors.toList()));
        lenient().when(ventaRepository.save(any())).thenAnswer(i -> {
            Venta venta = i.getArgument(0);
            if (venta.getId() == null) {
                venta.setId((long) ventas.size() + 1);
                ventas.add(venta);
            }
            return venta;
        });
        lenient().when(ventaRepository.findById(anyLong())).thenAnswer(i ->
            ventas.stream().filter(v -> v.getId().equals(i.getArgument(0))).findFirst());
        lenient().when(ventaRepository.findDelCorte(anyLong())).thenAnswer(i -> ventas.stream()
            .filter(v -> v.getCorte() != null && Objects.equals(v.getCorte().getId(), i.getArgument(0)))
            .collect(Collectors.toList()));
    }

    private Usuario usuario(long id, String correo, RolUsuario rol) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setCorreo(correo);
        usuario.setRol(rol);
        usuario.setActivo(true);
        lenient().when(usuarioRepository.findById(id)).thenReturn(Optional.of(usuario));
        return usuario;
    }

    private void producto(long id, String nombre, double precio) {
        Producto producto = new Producto();
        producto.setId(id);
        producto.setNombre(nombre);
        producto.setPrecio(precio);
        producto.setActivo(true);
        lenient().when(productoRepository.findParaActualizar(id)).thenReturn(Optional.of(producto));
    }

    private VentaDTO vender(MetodoPago metodo, long productoId, int piezas) {
        DetalleVentaDTO renglon = new DetalleVentaDTO();
        renglon.setProductoId(productoId);
        renglon.setCantidad(piezas);
        return registrar.registrarVenta(List.of(renglon), metodo, 7L);
    }

    /** Una caja de otro día, ya abierta (y si se indica, cortada). */
    private CorteCaja cajaDel(LocalDate fecha, Usuario abrio, boolean cortada) {
        CorteCaja corte = new CorteCaja();
        corte.setFecha(fecha);
        corte.setApertura(fecha.atTime(9, 0));
        corte.setUsuarioApertura(abrio);
        corte.setFondoInicial(500);
        if (cortada) {
            corte.setCierre(fecha.atTime(21, 0));
            corte.setUsuarioCierre(abrio);
            corte.setEfectivoContado(500.0);
            corte.setDiferencia(0.0);
        }
        corteRepository.save(corte);
        return corte;
    }

    @Test
    void sinCajaAbiertaNoSeVende() {
        assertThatThrownBy(() -> vender(MetodoPago.EFECTIVO, 1, 1))
            .isInstanceOf(CotizacionException.class)
            .hasMessage("Abre la caja antes de vender.");
    }

    @Test
    void laVentaEntraEnLaCajaAbierta() {
        CorteCajaDTO abierta = caja.abrirCaja(500, 7L);
        vender(MetodoPago.EFECTIVO, 1, 2);

        assertThat(ventas).singleElement().satisfies(v -> assertThat(v.getCorte().getId()).isEqualTo(abierta.getId()));
        assertThat(abierta.getFecha()).isEqualTo(LocalDate.now());
        assertThat(abierta.getUsuarioApertura()).isEqualTo("admin@nanosland.com");
    }

    @Test
    void laCajaAbiertaMuestraLoQueLlevaVendido() {
        caja.abrirCaja(300, 7L);
        vender(MetodoPago.EFECTIVO, 1, 2);
        vender(MetodoPago.TARJETA, 2, 1);

        CorteCajaDTO abierta = caja.cajaAbierta().orElseThrow();
        assertThat(abierta.isAbierta()).isTrue();
        assertThat(abierta.getVentasEfectivo()).isEqualTo(70);
        assertThat(abierta.getVentasTarjeta()).isEqualTo(45);
        assertThat(abierta.getEfectivoEsperado()).isEqualTo(370);
        assertThat(abierta.getDiferencia()).isNull();
    }

    @Test
    void elCorteComparaElEfectivoContadoConElQueDebeHaber() {
        caja.abrirCaja(500, 7L);
        vender(MetodoPago.EFECTIVO, 1, 2);        // 70
        vender(MetodoPago.TARJETA, 2, 1);         // 45
        vender(MetodoPago.TRANSFERENCIA, 2, 2);   // 90
        VentaDTO cancelada = vender(MetodoPago.EFECTIVO, 1, 1);
        cancelar.cancelarVenta(cancelada.getId(), 7L);

        CorteCajaDTO corte = caja.hacerCorte(560, "  Faltaron 10 de cambio  ", 7L);

        assertThat(corte.isAbierta()).isFalse();
        assertThat(corte.getVentasEfectivo()).isEqualTo(70);
        assertThat(corte.getVentasTarjeta()).isEqualTo(45);
        assertThat(corte.getVentasTransferencia()).isEqualTo(90);
        assertThat(corte.getTotalVendido()).isEqualTo(205);
        assertThat(corte.getNumeroVentas()).isEqualTo(3);
        assertThat(corte.getVentasCanceladas()).isEqualTo(1);
        assertThat(corte.getEfectivoEsperado()).isEqualTo(570);
        assertThat(corte.getEfectivoContado()).isEqualTo(560);
        assertThat(corte.getDiferencia()).isEqualTo(-10);
        assertThat(corte.getResultado()).isEqualTo("Faltante");
        assertThat(corte.getNota()).isEqualTo("Faltaron 10 de cambio");
        assertThat(corte.getUsuarioCierre()).isEqualTo("admin@nanosland.com");
        // Lo vendido de cada producto, sin la venta cancelada.
        assertThat(corte.getProductos()).extracting(p -> p.getNombre() + " " + p.getPiezas() + " " + p.getImporte())
            .containsExactly("Calcetín chico 2 70.0", "Calcetín grande 3 135.0");
    }

    @Test
    void sobranteYCuadra() {
        caja.abrirCaja(500, 7L);
        vender(MetodoPago.EFECTIVO, 1, 2);
        assertThat(caja.hacerCorte(580, null, 7L).getResultado()).isEqualTo("Sobrante");

        cortes.clear();
        ventas.clear();
        caja.abrirCaja(500, 7L);
        vender(MetodoPago.EFECTIVO, 1, 2);
        CorteCajaDTO cuadra = caja.hacerCorte(570, null, 7L);
        assertThat(cuadra.getResultado()).isEqualTo("Cuadra");
        assertThat(cuadra.getDiferencia()).isEqualTo(0);
    }

    @Test
    void hayUnCortePorDia() {
        caja.abrirCaja(500, 7L);
        caja.hacerCorte(500, null, 7L);

        assertThatThrownBy(() -> caja.abrirCaja(500, 7L))
            .hasMessage("Ya se hizo el corte de hoy. La caja se vuelve a abrir mañana.");
        assertThatThrownBy(() -> vender(MetodoPago.EFECTIVO, 1, 1))
            .hasMessage("Ya se hizo el corte de hoy. Las ventas se registran a partir de mañana.");
    }

    @Test
    void noSeAbreDosVeces() {
        caja.abrirCaja(500, 7L);

        assertThatThrownBy(() -> caja.abrirCaja(200, 7L)).hasMessage("La caja de hoy ya está abierta.");
    }

    @Test
    void laCajaDeAyerAbiertaPideSuCorte() {
        LocalDate ayer = LocalDate.now().minusDays(1);
        cajaDel(ayer, admin, false);
        String fecha = ayer.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        assertThatThrownBy(() -> vender(MetodoPago.EFECTIVO, 1, 1))
            .hasMessage("La caja del " + fecha + " sigue abierta. Haz ese corte y abre la de hoy para vender.");
        assertThatThrownBy(() -> caja.abrirCaja(500, 7L))
            .hasMessage("La caja del " + fecha + " sigue abierta. Haz ese corte antes de abrir la de hoy.");

        CorteCajaDTO deAyer = caja.hacerCorte(500, null, 7L);
        assertThat(deAyer.getFecha()).isEqualTo(ayer);
        caja.abrirCaja(400, 7L);
        vender(MetodoPago.EFECTIVO, 1, 1);
    }

    @Test
    void unaVentaDeUnCorteHechoNoSeCancela() {
        caja.abrirCaja(500, 7L);
        VentaDTO venta = vender(MetodoPago.EFECTIVO, 1, 1);
        caja.hacerCorte(535, null, 7L);

        assertThatThrownBy(() -> cancelar.cancelarVenta(venta.getId(), 1L))
            .hasMessageContaining("ya entró en el corte del")
            .hasMessageContaining("no se puede cancelar");
    }

    @Test
    void losMontosNoPuedenSerNegativos() {
        assertThatThrownBy(() -> caja.abrirCaja(-1, 7L)).hasMessage("El fondo no puede ser negativo.");
        caja.abrirCaja(0, 7L);
        assertThatThrownBy(() -> caja.hacerCorte(-5, null, 7L)).hasMessage("El efectivo contado no puede ser negativo.");
        assertThatThrownBy(() -> caja.hacerCorte(2_000_000, null, 7L)).hasMessageContaining("demasiado grande");
    }

    @Test
    void sinCajaAbiertaNoHayCorte() {
        assertThatThrownBy(() -> caja.hacerCorte(100, null, 7L))
            .hasMessage("La caja no está abierta: no hay corte que hacer.");
    }

    @Test
    void elAdministradorVeSusCortesYElDuenoTodos() {
        LocalDate hoy = LocalDate.now();
        cajaDel(hoy.minusDays(2), admin, true);
        cajaDel(hoy.minusDays(1), dueno, true);

        assertThat(caja.cortes(hoy.minusDays(7), hoy, 7L)).extracting(CorteCajaDTO::getFecha)
            .containsExactly(hoy.minusDays(2));
        assertThat(caja.cortes(hoy.minusDays(7), hoy, 1L)).hasSize(2);
    }

    @Test
    void elPdfDelCorte() throws Exception {
        caja.abrirCaja(500, 7L);
        vender(MetodoPago.EFECTIVO, 1, 2);
        vender(MetodoPago.TARJETA, 2, 1);
        CorteCajaDTO corte = caja.hacerCorte(560, "Faltaron 10", 7L);

        PdfReader lector = new PdfReader(pdf.generar(corte.getId()));
        String texto = new PdfTextExtractor(lector).getTextFromPage(1).replaceAll("\\s+", "");
        int paginas = lector.getNumberOfPages();
        lector.close();

        assertThat(paginas).isEqualTo(1);
        assertThat(texto).contains("CORTEDECAJA", "Fondoinicial$500.00", "Efectivoquedebehaber$570.00",
            "Efectivocontado$560.00", "Diferencia(faltante)-$10.00", "Tarjeta(noestáenlacaja)$45.00",
            "Calcetínchico2$70.00", "Nota:Faltaron10", "Entregó", "Recibió");
        assertThat(pdf.nombreArchivo(corte)).isEqualTo("Corte de caja " + LocalDate.now() + ".pdf");
    }

    @Test
    void laCajaAbiertaNoSeImprime() {
        CorteCajaDTO abierta = caja.abrirCaja(500, 7L);

        assertThatThrownBy(() -> pdf.generar(abierta.getId())).hasMessage("La caja sigue abierta: primero haz el corte.");
    }

    @Test
    void textosDeLaDiferencia() {
        assertThat(GenerarCorteCajaPdfUseCase.dineroConSigno(20.0)).isEqualTo("+$20.00");
        assertThat(GenerarCorteCajaPdfUseCase.dineroConSigno(-15.5)).isEqualTo("-$15.50");
        assertThat(GenerarCorteCajaPdfUseCase.dineroConSigno(0.0)).isEqualTo("$0.00");
    }
}
