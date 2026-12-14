package com.example.negocio.venta.usecase;

import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.ProductoDTO;
import com.mycompany.common.mapper.ProductoMapper;
import com.mycompany.persistencia.dominio.Producto;
import com.mycompany.persistencia.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/** Catálogo de productos que se venden aparte de los eventos. */
@Service
@RequiredArgsConstructor
public class GestionarProductoUseCase {

    private final ProductoRepository productoRepository;
    private final InventarioProductosUseCase inventario;
    private final com.mycompany.persistencia.repository.UsuarioRepository usuarioRepository;

    @Transactional(readOnly = true)
    public List<ProductoDTO> obtenerProductosActivos() {
        return productoRepository.findByActivoTrueOrderByNombreAsc().stream()
            .map(ProductoMapper::toDTO)
            .collect(Collectors.toList());
    }

    @Transactional
    public ProductoDTO crearProducto(String nombre, double precio) {
        return crearProducto(nombre, precio, null, null, null);
    }

    /**
     * @param existenciaInicial piezas que hay al darlo de alta; nulo si no se van a contar.
     * @param existenciaMinima  con cuántas o menos avisar que quedan pocas; nulo sin aviso.
     * @param usuarioId         quien lo da de alta (queda en el movimiento de la existencia inicial).
     */
    @Transactional
    public ProductoDTO crearProducto(String nombre, double precio, Integer existenciaInicial,
                                     Integer existenciaMinima, Long usuarioId) {
        validar(nombre, precio);
        validarMinimo(existenciaMinima);
        if (existenciaInicial != null) {
            InventarioProductosUseCase.validarConteo(existenciaInicial);
        }
        if (productoRepository.existsByNombreIgnoreCaseAndActivoTrue(nombre.trim())) {
            throw new CotizacionException("Ya existe un producto con ese nombre.");
        }
        Producto producto = new Producto();
        producto.setNombre(nombre.trim());
        producto.setPrecio(aCentavos(precio));
        producto.setActivo(true);
        producto.setExistenciaMinima(existenciaMinima);
        Producto guardado = productoRepository.save(producto);
        if (existenciaInicial != null) {
            com.mycompany.persistencia.dominio.Usuario usuario =
                usuarioId == null ? null : usuarioRepository.findById(usuarioId).orElse(null);
            inventario.mover(guardado, com.mycompany.persistencia.enums.TipoMovimientoInventario.CONTEO,
                existenciaInicial, usuario, null, "Existencia inicial");
        }
        return ProductoMapper.toDTO(guardado);
    }

    /** Cambiar el precio no afecta las ventas anteriores: cada venta guarda el suyo. */
    @Transactional
    public ProductoDTO actualizarProducto(Long id, String nombre, double precio) {
        return actualizarProducto(id, nombre, precio, obtenerActivo(id).getExistenciaMinima());
    }

    /**
     * La existencia no se cambia aquí: se surte o se cuenta, para que quede el movimiento.
     *
     * @param existenciaMinima con cuántas o menos avisar que quedan pocas; nulo sin aviso.
     */
    @Transactional
    public ProductoDTO actualizarProducto(Long id, String nombre, double precio, Integer existenciaMinima) {
        validar(nombre, precio);
        validarMinimo(existenciaMinima);
        Producto producto = obtenerActivo(id);
        if (productoRepository.existsByNombreIgnoreCaseAndActivoTrueAndIdNot(nombre.trim(), id)) {
            throw new CotizacionException("Ya existe otro producto con ese nombre.");
        }
        producto.setNombre(nombre.trim());
        producto.setPrecio(aCentavos(precio));
        producto.setExistenciaMinima(existenciaMinima);
        return ProductoMapper.toDTO(producto);
    }

    /** Lo deja de ofrecer; las ventas anteriores conservan su producto. */
    @Transactional
    public void eliminarProducto(Long id) {
        obtenerActivo(id).setActivo(false);
    }

    private Producto obtenerActivo(Long id) {
        if (id == null) {
            throw new CotizacionException("Debe indicar el producto.");
        }
        return productoRepository.findById(id)
            .filter(Producto::isActivo)
            .orElseThrow(() -> new CotizacionException("El producto no existe o ya fue eliminado."));
    }

    private static void validar(String nombre, double precio) {
        if (nombre == null || nombre.isBlank()) {
            throw new CotizacionException("Escribe el nombre del producto.");
        }
        if (nombre.trim().length() > 255) {
            throw new CotizacionException("El nombre es demasiado largo (máximo 255 caracteres).");
        }
        if (Double.isNaN(precio) || Double.isInfinite(precio) || aCentavos(precio) <= 0) {
            throw new CotizacionException("El precio debe ser mayor a cero.");
        }
    }

    private static void validarMinimo(Integer existenciaMinima) {
        if (existenciaMinima == null) return;
        if (existenciaMinima < 0) {
            throw new CotizacionException("El aviso de pocas piezas no puede ser negativo.");
        }
        if (existenciaMinima > InventarioProductosUseCase.PIEZAS_MAXIMAS) {
            throw new CotizacionException("El aviso de pocas piezas es demasiado grande.");
        }
    }

    private static double aCentavos(double monto) {
        return Math.round(monto * 100.0) / 100.0;
    }
}
