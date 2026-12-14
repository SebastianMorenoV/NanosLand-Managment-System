package com.example.negocio.venta.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.DetalleVentaDTO;
import com.mycompany.common.dtos.ProductoDTO;
import com.mycompany.common.mapper.ProductoMapper;
import com.mycompany.persistencia.dominio.MovimientoInventario;
import com.mycompany.persistencia.dominio.Producto;
import com.mycompany.persistencia.dominio.Usuario;
import com.mycompany.persistencia.dominio.Venta;
import com.mycompany.persistencia.enums.MetodoPago;
import com.mycompany.persistencia.enums.RolUsuario;
import com.mycompany.persistencia.enums.TipoMovimientoInventario;
import com.mycompany.persistencia.repository.MovimientoInventarioRepository;
import com.mycompany.persistencia.repository.ProductoRepository;
import com.mycompany.persistencia.repository.UsuarioRepository;
import com.mycompany.persistencia.repository.VentaRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InventarioProductosTest {

    @Mock ProductoRepository productoRepository;
    @Mock VentaRepository ventaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock MovimientoInventarioRepository movimientoRepository;
    @Mock com.mycompany.persistencia.repository.CorteCajaRepository corteRepository;

    InventarioProductosUseCase inventario;
    RegistrarVentaUseCase registrar;
    CancelarVentaUseCase cancelar;
    GestionarProductoUseCase productos;

    Usuario admin;
    Producto calcetinChico;
    Producto calcetinGrande;
    /** Lo que se guardó como movimiento, en orden. */
    final List<MovimientoInventario> movimientos = new ArrayList<>();

    @BeforeEach
    void setUp() {
        inventario = new InventarioProductosUseCase(productoRepository, movimientoRepository, usuarioRepository);
        CorteCajaUseCase corteCaja = new CorteCajaUseCase(corteRepository, ventaRepository, usuarioRepository);
        registrar = new RegistrarVentaUseCase(ventaRepository, productoRepository, usuarioRepository, inventario, corteCaja);
        // La caja de hoy está abierta.
        com.mycompany.persistencia.dominio.CorteCaja caja = new com.mycompany.persistencia.dominio.CorteCaja();
        caja.setId(1L);
        caja.setFecha(java.time.LocalDate.now());
        caja.setApertura(java.time.LocalDateTime.now());
        lenient().when(corteRepository.findFirstByCierreIsNullOrderByAperturaDesc()).thenReturn(Optional.of(caja));
        cancelar = new CancelarVentaUseCase(ventaRepository, usuarioRepository, inventario);
        productos = new GestionarProductoUseCase(productoRepository, inventario, usuarioRepository);

        admin = new Usuario();
        admin.setId(7L);
        admin.setCorreo("admin@nanosland.com");
        admin.setRol(RolUsuario.ADMINISTRADOR);
        admin.setActivo(true);
        lenient().when(usuarioRepository.findById(7L)).thenReturn(Optional.of(admin));

        calcetinChico = producto(1L, "Calcetín chico", 35, 10);
        calcetinGrande = producto(2L, "Calcetín grande", 45, null);

        lenient().when(ventaRepository.save(any())).thenAnswer(i -> {
            Venta venta = i.getArgument(0);
            if (venta.getId() == null) venta.setId(100L);
            return venta;
        });
        lenient().when(productoRepository.save(any())).thenAnswer(i -> {
            Producto producto = i.getArgument(0);
            if (producto.getId() == null) producto.setId(50L);
            return producto;
        });
        lenient().when(movimientoRepository.save(any())).thenAnswer(i -> {
            movimientos.add(i.getArgument(0));
            return i.getArgument(0);
        });
    }

    private Producto producto(long id, String nombre, double precio, Integer existencia) {
        Producto producto = new Producto();
        producto.setId(id);
        producto.setNombre(nombre);
        producto.setPrecio(precio);
        producto.setActivo(true);
        producto.setExistencia(existencia);
        lenient().when(productoRepository.findParaActualizar(id)).thenReturn(Optional.of(producto));
        lenient().when(productoRepository.findById(id)).thenReturn(Optional.of(producto));
        return producto;
    }

    private static DetalleVentaDTO renglon(long productoId, int cantidad) {
        DetalleVentaDTO renglon = new DetalleVentaDTO();
        renglon.setProductoId(productoId);
        renglon.setCantidad(cantidad);
        return renglon;
    }

    private Venta vender(DetalleVentaDTO... renglones) {
        registrar.registrarVenta(List.of(renglones), MetodoPago.EFECTIVO, 7L);
        org.mockito.ArgumentCaptor<Venta> guardada = org.mockito.ArgumentCaptor.forClass(Venta.class);
        verify(ventaRepository, org.mockito.Mockito.atLeastOnce()).save(guardada.capture());
        Venta venta = guardada.getValue();
        lenient().when(ventaRepository.findById(venta.getId())).thenReturn(Optional.of(venta));
        return venta;
    }

    @Test
    void laVentaRestaLasPiezasYDejaElMovimiento() {
        Venta venta = vender(renglon(1, 3));

        assertThat(calcetinChico.getExistencia()).isEqualTo(7);
        assertThat(movimientos).singleElement().satisfies(m -> {
            assertThat(m.getTipo()).isEqualTo(TipoMovimientoInventario.VENTA);
            assertThat(m.getCantidad()).isEqualTo(-3);
            assertThat(m.getExistenciaResultante()).isEqualTo(7);
            assertThat(m.getVenta()).isSameAs(venta);
            assertThat(m.getUsuario()).isSameAs(admin);
        });
    }

    @Test
    void noDejaVenderMasDeLoQueHay() {
        assertThatThrownBy(() -> vender(renglon(1, 11)))
            .isInstanceOf(CotizacionException.class)
            .hasMessage("Solo quedan 10 de Calcetín chico. Ajusta la cantidad de la venta.");

        assertThat(calcetinChico.getExistencia()).isEqualTo(10);
        verify(ventaRepository, never()).save(any());
        assertThat(movimientos).isEmpty();
    }

    @Test
    void elMismoProductoEnDosRenglonesCuentaJunto() {
        assertThatThrownBy(() -> vender(renglon(1, 6), renglon(1, 5)))
            .hasMessageContaining("Solo quedan 10");
    }

    @Test
    void unProductoAgotadoNoSeVende() {
        calcetinChico.setExistencia(0);

        assertThatThrownBy(() -> vender(renglon(1, 1)))
            .hasMessage("Ya no hay Calcetín chico. Quítalo de la venta o surte el producto.");
    }

    @Test
    void unProductoSinContarSeVendeSinLimiteYSinMovimiento() {
        vender(renglon(2, 500));

        assertThat(calcetinGrande.getExistencia()).isNull();
        assertThat(movimientos).isEmpty();
    }

    @Test
    void cancelarLaVentaRegresaLasPiezas() {
        Venta venta = vender(renglon(1, 4), renglon(2, 2));
        movimientos.clear();

        cancelar.cancelarVenta(venta.getId(), 7L);

        assertThat(calcetinChico.getExistencia()).isEqualTo(10);
        assertThat(calcetinGrande.getExistencia()).isNull();
        assertThat(movimientos).singleElement().satisfies(m -> {
            assertThat(m.getTipo()).isEqualTo(TipoMovimientoInventario.CANCELACION);
            assertThat(m.getCantidad()).isEqualTo(4);
            assertThat(m.getExistenciaResultante()).isEqualTo(10);
        });
    }

    @Test
    void surtirSumaLasPiezas() {
        ProductoDTO resultado = inventario.surtir(1L, 24, "  Llegó el pedido  ", 7L);

        assertThat(resultado.getExistencia()).isEqualTo(34);
        assertThat(movimientos).singleElement().satisfies(m -> {
            assertThat(m.getTipo()).isEqualTo(TipoMovimientoInventario.SURTIDO);
            assertThat(m.getCantidad()).isEqualTo(24);
            assertThat(m.getNota()).isEqualTo("Llegó el pedido");
        });
    }

    @Test
    void paraSurtirPrimeroHayQueContar() {
        assertThatThrownBy(() -> inventario.surtir(2L, 10, null, 7L))
            .hasMessageContaining("Primero cuenta cuántas piezas de Calcetín grande hay ahora");
        assertThat(movimientos).isEmpty();
    }

    @Test
    void surtirPideUnaCantidadValida() {
        assertThatThrownBy(() -> inventario.surtir(1L, 0, null, 7L)).hasMessage("Escribe cuántas piezas llegaron.");
        assertThatThrownBy(() -> inventario.surtir(1L, 100_000, null, 7L)).hasMessageContaining("No pueden ser más de");
    }

    @Test
    void contarPoneLoQueHayYGuardaLaDiferencia() {
        inventario.contar(1L, 8, "Faltaban 2", 7L);

        assertThat(calcetinChico.getExistencia()).isEqualTo(8);
        assertThat(movimientos).singleElement().satisfies(m -> {
            assertThat(m.getTipo()).isEqualTo(TipoMovimientoInventario.CONTEO);
            assertThat(m.getCantidad()).isEqualTo(-2);
            assertThat(m.getExistenciaResultante()).isEqualTo(8);
        });
    }

    @Test
    void elPrimerConteoEmpiezaALlevarLaCuenta() {
        inventario.contar(2L, 30, null, 7L);

        assertThat(calcetinGrande.getExistencia()).isEqualTo(30);
        assertThat(movimientos.get(0).getCantidad()).isEqualTo(30);

        // Ya contado, la venta resta.
        vender(renglon(2, 5));
        assertThat(calcetinGrande.getExistencia()).isEqualTo(25);
    }

    @Test
    void elConteoNoPuedeSerNegativo() {
        assertThatThrownBy(() -> inventario.contar(1L, -1, null, 7L))
            .hasMessage("Las piezas no pueden ser negativas.");
    }

    @Test
    void sinSesionNoSeSurteNiSeCuenta() {
        assertThatThrownBy(() -> inventario.surtir(1L, 5, null, null)).hasMessage("Inicia sesión para surtir.");
        assertThatThrownBy(() -> inventario.contar(1L, 5, null, 99L)).hasMessage("Inicia sesión para capturar el conteo.");
    }

    @Test
    void altaConExistenciaInicialYAviso() {
        ProductoDTO nuevo = productos.crearProducto("Calcetín bebé", 30, 15, 5, 7L);

        assertThat(nuevo.getExistencia()).isEqualTo(15);
        assertThat(nuevo.getExistenciaMinima()).isEqualTo(5);
        assertThat(movimientos).singleElement().satisfies(m -> {
            assertThat(m.getTipo()).isEqualTo(TipoMovimientoInventario.CONTEO);
            assertThat(m.getNota()).isEqualTo("Existencia inicial");
        });
    }

    @Test
    void altaSinExistenciaQuedaSinContar() {
        ProductoDTO nuevo = productos.crearProducto("Gorro", 50, null, null, 7L);

        assertThat(nuevo.isSinContar()).isTrue();
        assertThat(movimientos).isEmpty();
    }

    @Test
    void editarNoCambiaLaExistencia() {
        productos.actualizarProducto(1L, "Calcetín chico", 40, 3);

        assertThat(calcetinChico.getExistencia()).isEqualTo(10);
        assertThat(calcetinChico.getExistenciaMinima()).isEqualTo(3);
        assertThat(calcetinChico.getPrecio()).isEqualTo(40);
    }

    @Test
    void elAvisoNoPuedeSerNegativo() {
        assertThatThrownBy(() -> productos.actualizarProducto(1L, "Calcetín chico", 40, -1))
            .hasMessage("El aviso de pocas piezas no puede ser negativo.");
    }

    @Test
    void textoDeLaExistencia() {
        calcetinChico.setExistenciaMinima(3);
        calcetinChico.setExistencia(12);
        assertThat(ProductoMapper.toDTO(calcetinChico).getTextoExistencia()).isEqualTo("Quedan 12");
        assertThat(ProductoMapper.toDTO(calcetinChico).isQuedanPocos()).isFalse();

        calcetinChico.setExistencia(3);
        assertThat(ProductoMapper.toDTO(calcetinChico).isQuedanPocos()).isTrue();

        calcetinChico.setExistencia(0);
        assertThat(ProductoMapper.toDTO(calcetinChico).getTextoExistencia()).isEqualTo("Agotado");
        assertThat(ProductoMapper.toDTO(calcetinChico).isAgotado()).isTrue();
        assertThat(ProductoMapper.toDTO(calcetinChico).isQuedanPocos()).isFalse();

        assertThat(ProductoMapper.toDTO(calcetinGrande).getTextoExistencia()).isEqualTo("Sin contar");
    }
}
