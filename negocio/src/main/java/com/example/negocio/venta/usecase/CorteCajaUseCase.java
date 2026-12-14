package com.example.negocio.venta.usecase;

import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.CorteCajaDTO;
import com.mycompany.persistencia.dominio.CorteCaja;
import com.mycompany.persistencia.dominio.DetalleVenta;
import com.mycompany.persistencia.dominio.Usuario;
import com.mycompany.persistencia.dominio.Venta;
import com.mycompany.persistencia.enums.EstadoVenta;
import com.mycompany.persistencia.enums.RolUsuario;
import com.mycompany.persistencia.repository.CorteCajaRepository;
import com.mycompany.persistencia.repository.UsuarioRepository;
import com.mycompany.persistencia.repository.VentaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Caja de las ventas de productos, una por día: se abre con el fondo (el efectivo con el que
 * empieza) y al final del día se hace el corte. No se puede vender con la caja cerrada.
 *
 * El corte compara el efectivo que debería haber (fondo + ventas en efectivo) con el que se
 * contó. Las ventas con tarjeta o transferencia se muestran aparte porque no están en la caja.
 * Los pagos de los eventos no entran.
 */
@Service
@RequiredArgsConstructor
public class CorteCajaUseCase {

    /** Límite de un monto capturado (fondo o efectivo contado), para detectar errores de captura. */
    public static final double MONTO_MAXIMO = 1_000_000;

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CorteCajaRepository corteRepository;
    private final VentaRepository ventaRepository;
    private final UsuarioRepository usuarioRepository;

    /** La caja abierta, con lo que lleva vendido; vacío si está cerrada. */
    @Transactional(readOnly = true)
    public Optional<CorteCajaDTO> cajaAbierta() {
        return corteRepository.findFirstByCierreIsNullOrderByAperturaDesc().map(this::aDTO);
    }

    /** El corte (o la caja abierta) de un día; vacío si ese día no se abrió la caja. */
    @Transactional(readOnly = true)
    public Optional<CorteCajaDTO> delDia(LocalDate fecha) {
        return fecha == null ? Optional.empty() : corteRepository.findByFecha(fecha).map(this::aDTO);
    }

    /** Abre la caja de hoy con el efectivo con el que empieza. */
    @Transactional
    public CorteCajaDTO abrirCaja(double fondoInicial, Long usuarioId) {
        Usuario usuario = usuario(usuarioId, "abrir la caja");
        validarMonto(fondoInicial, "El fondo");
        LocalDate hoy = LocalDate.now();
        Optional<CorteCaja> abierta = corteRepository.findFirstByCierreIsNullOrderByAperturaDesc();
        if (abierta.isPresent()) {
            if (abierta.get().getFecha().equals(hoy)) {
                throw new CotizacionException("La caja de hoy ya está abierta.");
            }
            throw new CotizacionException("La caja del " + abierta.get().getFecha().format(DIA)
                + " sigue abierta. Haz ese corte antes de abrir la de hoy.");
        }
        if (corteRepository.existsByFecha(hoy)) {
            throw new CotizacionException("Ya se hizo el corte de hoy. La caja se vuelve a abrir mañana.");
        }
        CorteCaja caja = new CorteCaja();
        caja.setFecha(hoy);
        caja.setApertura(LocalDateTime.now());
        caja.setUsuarioApertura(usuario);
        caja.setFondoInicial(aCentavos(fondoInicial));
        caja.setEfectivoEsperado(caja.getFondoInicial());
        return aDTO(corteRepository.save(caja));
    }

    /**
     * Hace el corte de la caja abierta: guarda los totales, el efectivo contado y la diferencia,
     * y cierra la caja.
     */
    @Transactional
    public CorteCajaDTO hacerCorte(double efectivoContado, String nota, Long usuarioId) {
        Usuario usuario = usuario(usuarioId, "hacer el corte");
        validarMonto(efectivoContado, "El efectivo contado");
        CorteCaja caja = corteRepository.findFirstByCierreIsNullOrderByAperturaDesc()
            .orElseThrow(() -> new CotizacionException("La caja no está abierta: no hay corte que hacer."));
        String notaLimpia = nota == null || nota.isBlank() ? null : nota.trim();
        if (notaLimpia != null && notaLimpia.length() > 255) {
            throw new CotizacionException("La nota es demasiado larga (máximo 255 caracteres).");
        }
        calcular(caja, ventaRepository.findDelCorte(caja.getId()));
        caja.setEfectivoContado(aCentavos(efectivoContado));
        caja.setDiferencia(aCentavos(caja.getEfectivoContado() - caja.getEfectivoEsperado()));
        caja.setNota(notaLimpia);
        caja.setCierre(LocalDateTime.now());
        caja.setUsuarioCierre(usuario);
        return aDTO(caja);
    }

    /**
     * Los cortes entre dos días, los más recientes primero. El dueño ve todos; el administrador,
     * los de las cajas que él abrió o cortó.
     */
    @Transactional(readOnly = true)
    public List<CorteCajaDTO> cortes(LocalDate desde, LocalDate hasta, Long usuarioId) {
        if (desde == null || hasta == null || desde.isAfter(hasta)) {
            throw new CotizacionException("Elige un rango de fechas válido.");
        }
        Usuario usuario = usuario(usuarioId, "ver los cortes");
        return corteRepository.findEntre(desde, hasta).stream()
            .filter(c -> usuario.getRol() == RolUsuario.DUEÑO
                || esDe(c.getUsuarioApertura(), usuario) || esDe(c.getUsuarioCierre(), usuario))
            .map(this::aDTO)
            .collect(Collectors.toList());
    }

    /** Un corte con sus totales y lo que se vendió de cada producto. */
    @Transactional(readOnly = true)
    public CorteCajaDTO detalle(Long corteId) {
        if (corteId == null) {
            throw new CotizacionException("Debe indicar el corte.");
        }
        return corteRepository.findById(corteId).map(this::aDTO)
            .orElseThrow(() -> new CotizacionException("El corte no existe."));
    }

    /**
     * La caja en la que entra una venta nueva: la abierta de hoy. Sin caja abierta no se vende.
     */
    CorteCaja cajaParaVender() {
        CorteCaja caja = corteRepository.findFirstByCierreIsNullOrderByAperturaDesc().orElse(null);
        LocalDate hoy = LocalDate.now();
        if (caja == null) {
            throw new CotizacionException(corteRepository.existsByFecha(hoy)
                ? "Ya se hizo el corte de hoy. Las ventas se registran a partir de mañana."
                : "Abre la caja antes de vender.");
        }
        if (!caja.getFecha().equals(hoy)) {
            throw new CotizacionException("La caja del " + caja.getFecha().format(DIA)
                + " sigue abierta. Haz ese corte y abre la de hoy para vender.");
        }
        return caja;
    }

    /** Una venta que ya entró en un corte no se cancela: cambiaría lo que se entregó. */
    static void validarCancelacion(Venta venta) {
        CorteCaja corte = venta.getCorte();
        if (corte != null && !corte.isAbierta()) {
            throw new CotizacionException("Esta venta ya entró en el corte del " + corte.getFecha().format(DIA)
                + " y no se puede cancelar.");
        }
    }

    /** Calcula los totales de la caja con sus ventas (sin las canceladas). */
    static void calcular(CorteCaja caja, List<Venta> ventas) {
        double efectivo = 0, tarjeta = 0, transferencia = 0;
        int numero = 0, canceladas = 0;
        for (Venta venta : ventas) {
            if (venta.getEstado() == EstadoVenta.CANCELADA) {
                canceladas++;
                continue;
            }
            numero++;
            switch (venta.getMetodoPago()) {
                case EFECTIVO: efectivo += venta.getTotal(); break;
                case TARJETA: tarjeta += venta.getTotal(); break;
                case TRANSFERENCIA: transferencia += venta.getTotal(); break;
                default: break;
            }
        }
        caja.setVentasEfectivo(aCentavos(efectivo));
        caja.setVentasTarjeta(aCentavos(tarjeta));
        caja.setVentasTransferencia(aCentavos(transferencia));
        caja.setNumeroVentas(numero);
        caja.setVentasCanceladas(canceladas);
        caja.setEfectivoEsperado(aCentavos(caja.getFondoInicial() + efectivo));
    }

    /** Piezas e importe de cada producto, en el orden en que se vendieron por primera vez. */
    static List<CorteCajaDTO.ProductoVendido> productosVendidos(List<Venta> ventas) {
        Map<String, CorteCajaDTO.ProductoVendido> porProducto = new LinkedHashMap<>();
        for (Venta venta : ventas) {
            if (venta.getEstado() == EstadoVenta.CANCELADA) continue;
            for (DetalleVenta detalle : venta.getDetalles()) {
                String nombre = detalle.getProducto().getNombre();
                CorteCajaDTO.ProductoVendido vendido = porProducto.computeIfAbsent(nombre,
                    n -> new CorteCajaDTO.ProductoVendido(n, 0, 0));
                vendido.setPiezas(vendido.getPiezas() + detalle.getCantidad());
                vendido.setImporte(aCentavos(vendido.getImporte() + detalle.getSubtotal()));
            }
        }
        return List.copyOf(porProducto.values());
    }

    private CorteCajaDTO aDTO(CorteCaja caja) {
        List<Venta> ventas = caja.getId() == null ? List.of() : ventaRepository.findDelCorte(caja.getId());
        if (caja.isAbierta()) {
            // Abierta: lo que lleva hasta ahora (no se guarda hasta el corte).
            calcular(caja, ventas);
        }
        CorteCajaDTO dto = new CorteCajaDTO();
        dto.setId(caja.getId());
        dto.setFecha(caja.getFecha());
        dto.setApertura(caja.getApertura());
        dto.setUsuarioApertura(caja.getUsuarioApertura() != null ? caja.getUsuarioApertura().getCorreo() : null);
        dto.setFondoInicial(caja.getFondoInicial());
        dto.setCierre(caja.getCierre());
        dto.setUsuarioCierre(caja.getUsuarioCierre() != null ? caja.getUsuarioCierre().getCorreo() : null);
        dto.setVentasEfectivo(caja.getVentasEfectivo());
        dto.setVentasTarjeta(caja.getVentasTarjeta());
        dto.setVentasTransferencia(caja.getVentasTransferencia());
        dto.setNumeroVentas(caja.getNumeroVentas());
        dto.setVentasCanceladas(caja.getVentasCanceladas());
        dto.setEfectivoEsperado(caja.getEfectivoEsperado());
        dto.setEfectivoContado(caja.getEfectivoContado());
        dto.setDiferencia(caja.getDiferencia());
        dto.setNota(caja.getNota());
        dto.setProductos(productosVendidos(ventas));
        return dto;
    }

    private static boolean esDe(Usuario quien, Usuario usuario) {
        return quien != null && Objects.equals(quien.getId(), usuario.getId());
    }

    private Usuario usuario(Long usuarioId, String accion) {
        Usuario usuario = usuarioId == null ? null : usuarioRepository.findById(usuarioId).orElse(null);
        if (usuario == null || !usuario.isActivo()) {
            throw new CotizacionException("Inicia sesión para " + accion + ".");
        }
        return usuario;
    }

    private static void validarMonto(double monto, String que) {
        if (Double.isNaN(monto) || Double.isInfinite(monto) || monto < 0) {
            throw new CotizacionException(que + " no puede ser negativo.");
        }
        if (monto >= MONTO_MAXIMO) {
            throw new CotizacionException(que + " es demasiado grande. Revisa la cantidad.");
        }
    }

    private static double aCentavos(double monto) {
        return Math.round(monto * 100.0) / 100.0;
    }
}
