package com.example.negocio.venta.usecase;

import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.MovimientoInventarioDTO;
import com.mycompany.common.dtos.ProductoDTO;
import com.mycompany.common.mapper.MovimientoInventarioMapper;
import com.mycompany.common.mapper.ProductoMapper;
import com.mycompany.persistencia.dominio.DetalleVenta;
import com.mycompany.persistencia.dominio.MovimientoInventario;
import com.mycompany.persistencia.dominio.Producto;
import com.mycompany.persistencia.dominio.Usuario;
import com.mycompany.persistencia.dominio.Venta;
import com.mycompany.persistencia.enums.TipoMovimientoInventario;
import com.mycompany.persistencia.repository.MovimientoInventarioRepository;
import com.mycompany.persistencia.repository.ProductoRepository;
import com.mycompany.persistencia.repository.UsuarioRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Existencia de los productos: surtir, contar y el historial de movimientos. Las ventas y sus
 * cancelaciones también pasan por aquí para restar o regresar las piezas.
 *
 * Un producto que nunca se ha contado no lleva existencia: se vende sin límite hasta que se
 * capture su primer conteo.
 */
@Service
@RequiredArgsConstructor
public class InventarioProductosUseCase {

    /** Límite de piezas en un movimiento o conteo, para detectar errores de captura. */
    public static final int PIEZAS_MAXIMAS = 99_999;

    private final ProductoRepository productoRepository;
    private final MovimientoInventarioRepository movimientoRepository;
    private final UsuarioRepository usuarioRepository;

    /** Llegó mercancía: suma las piezas. El producto ya debe estar contado. */
    @Transactional
    public ProductoDTO surtir(Long productoId, int piezas, String nota, Long usuarioId) {
        Usuario usuario = usuario(usuarioId, "surtir");
        if (piezas <= 0) {
            throw new CotizacionException("Escribe cuántas piezas llegaron.");
        }
        if (piezas > PIEZAS_MAXIMAS) {
            throw new CotizacionException("No pueden ser más de " + String.format("%,d", PIEZAS_MAXIMAS) + " piezas.");
        }
        Producto producto = paraActualizar(productoId);
        if (!producto.controlaExistencia()) {
            throw new CotizacionException("Primero cuenta cuántas piezas de " + producto.getNombre()
                + " hay ahora, con el botón Contar. Después ya puedes surtir.");
        }
        if ((long) producto.getExistencia() + piezas > PIEZAS_MAXIMAS) {
            throw new CotizacionException("La existencia no puede pasar de " + String.format("%,d", PIEZAS_MAXIMAS) + " piezas.");
        }
        mover(producto, TipoMovimientoInventario.SURTIDO, piezas, usuario, null, nota);
        return ProductoMapper.toDTO(producto);
    }

    /**
     * Se contaron las piezas: la existencia pasa a ser la contada y la diferencia queda como
     * movimiento. Así también se empieza a llevar la cuenta de un producto.
     */
    @Transactional
    public ProductoDTO contar(Long productoId, int piezasContadas, String nota, Long usuarioId) {
        Usuario usuario = usuario(usuarioId, "capturar el conteo");
        validarConteo(piezasContadas);
        Producto producto = paraActualizar(productoId);
        int anterior = producto.controlaExistencia() ? producto.getExistencia() : 0;
        mover(producto, TipoMovimientoInventario.CONTEO, piezasContadas - anterior, usuario, null, nota);
        return ProductoMapper.toDTO(producto);
    }

    /** Historial de un producto, lo más reciente primero. */
    @Transactional(readOnly = true)
    public List<MovimientoInventarioDTO> movimientos(Long productoId) {
        if (productoId == null) {
            throw new CotizacionException("Debe indicar el producto.");
        }
        return movimientoRepository.findDelProducto(productoId).stream()
            .map(MovimientoInventarioMapper::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * Antes de guardar una venta: revisa que alcance cada producto. Los productos sin contar
     * siempre alcanzan.
     */
    void validarQueAlcance(Producto producto, int piezas) {
        if (!producto.controlaExistencia() || producto.getExistencia() >= piezas) {
            return;
        }
        if (producto.getExistencia() <= 0) {
            throw new CotizacionException("Ya no hay " + producto.getNombre() + ". Quítalo de la venta o surte el producto.");
        }
        throw new CotizacionException("Solo quedan " + producto.getExistencia() + " de " + producto.getNombre()
            + ". Ajusta la cantidad de la venta.");
    }

    /** Resta las piezas de una venta ya guardada (solo de los productos que se cuentan). */
    void salidaPorVenta(Venta venta, Usuario usuario) {
        for (DetalleVenta detalle : venta.getDetalles()) {
            Producto producto = detalle.getProducto();
            if (producto.controlaExistencia()) {
                mover(producto, TipoMovimientoInventario.VENTA, -detalle.getCantidad(), usuario, venta, null);
            }
        }
    }

    /** Regresa las piezas de una venta cancelada (solo de los productos que se cuentan). */
    void entradaPorCancelacion(Venta venta, Usuario usuario) {
        for (DetalleVenta detalle : venta.getDetalles()) {
            Producto producto = productoRepository.findParaActualizar(detalle.getProducto().getId())
                .orElse(detalle.getProducto());
            if (producto.controlaExistencia()) {
                mover(producto, TipoMovimientoInventario.CANCELACION, detalle.getCantidad(), usuario, venta, null);
            }
        }
    }

    /** Valida la existencia inicial o un conteo. */
    static void validarConteo(int piezas) {
        if (piezas < 0) {
            throw new CotizacionException("Las piezas no pueden ser negativas.");
        }
        if (piezas > PIEZAS_MAXIMAS) {
            throw new CotizacionException("No pueden ser más de " + String.format("%,d", PIEZAS_MAXIMAS) + " piezas.");
        }
    }

    /** Cambia la existencia y deja el movimiento. */
    void mover(Producto producto, TipoMovimientoInventario tipo, int cantidad, Usuario usuario, Venta venta, String nota) {
        int resultante = (producto.controlaExistencia() ? producto.getExistencia() : 0) + cantidad;
        producto.setExistencia(resultante);
        MovimientoInventario movimiento = new MovimientoInventario();
        movimiento.setProducto(producto);
        movimiento.setTipo(tipo);
        movimiento.setCantidad(cantidad);
        movimiento.setExistenciaResultante(resultante);
        movimiento.setFechaHora(LocalDateTime.now());
        movimiento.setUsuario(usuario);
        movimiento.setVenta(venta);
        movimiento.setNota(nota(nota));
        movimientoRepository.save(movimiento);
    }

    Producto paraActualizar(Long productoId) {
        if (productoId == null) {
            throw new CotizacionException("Debe indicar el producto.");
        }
        return productoRepository.findParaActualizar(productoId)
            .filter(Producto::isActivo)
            .orElseThrow(() -> new CotizacionException("El producto no existe o ya fue eliminado."));
    }

    private Usuario usuario(Long usuarioId, String accion) {
        Usuario usuario = usuarioId == null ? null : usuarioRepository.findById(usuarioId).orElse(null);
        if (usuario == null || !usuario.isActivo()) {
            throw new CotizacionException("Inicia sesión para " + accion + ".");
        }
        return usuario;
    }

    private static String nota(String nota) {
        if (nota == null || nota.isBlank()) return null;
        String limpia = nota.trim();
        if (limpia.length() > 255) {
            throw new CotizacionException("La nota es demasiado larga (máximo 255 caracteres).");
        }
        return limpia;
    }
}
