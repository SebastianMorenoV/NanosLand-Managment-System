package com.example.negocio.cotizacion.usecase;

import com.example.negocio.exception.CotizacionException;
import com.example.negocio.precio.Dinero;
import com.mycompany.common.dtos.MejoraServicioDTO;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.CotizacionMejora;
import com.mycompany.persistencia.dominio.Servicio;
import com.mycompany.persistencia.enums.CategoriaServicio;
import com.mycompany.persistencia.repository.ServicioRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Mejoras al paquete de una cotización: un servicio que incluye el paquete se cambia por otro del
 * catálogo y se cobra solo la diferencia que se acordó con el cliente (p. ej. la payasita de 2 horas
 * por la de 3 horas con pintacaritas, +$350). La pantalla propone la diferencia con los precios del
 * catálogo ({@link #diferenciaSugerida}), pero se puede cambiar: muchos servicios incluidos no tienen
 * precio propio en el catálogo, y la diferencia final es la que se acuerda con el cliente.
 */
public final class MejorasCotizacion {

    /** Lo más que se puede cobrar por una mejora (evita errores de captura con ceros de más). */
    public static final double PRECIO_MAXIMO = 1_000_000;

    private MejorasCotizacion() {
    }

    /**
     * Diferencia que se propone cobrar por cambiar un servicio incluido por otro: lo que cuesta de más
     * el nuevo en el catálogo, por las piezas que incluye el paquete (80 bollitos de $19 por rellenos
     * de $21: 80 × $2 = $160). Si el nuevo cuesta lo mismo o menos, $0.
     */
    public static double diferenciaSugerida(double precioOriginal, double precioNuevo, int cantidad) {
        double porPieza = Math.max(0, precioNuevo - Math.max(0, precioOriginal));
        return Dinero.aCentavos(Math.min(PRECIO_MAXIMO, porPieza * Math.max(1, cantidad)));
    }

    /** Suma de lo que se cobra por las mejoras capturadas en pantalla, redondeada a centavos. */
    public static double subtotal(Collection<MejoraServicioDTO> mejoras) {
        if (mejoras == null) return 0;
        return Dinero.aCentavos(mejoras.stream().filter(Objects::nonNull).mapToDouble(MejoraServicioDTO::getPrecio).sum());
    }

    /** Suma de lo que se cobra por las mejoras guardadas, redondeada a centavos. */
    public static double total(Collection<CotizacionMejora> mejoras) {
        if (mejoras == null) return 0;
        return Dinero.aCentavos(mejoras.stream().filter(Objects::nonNull).mapToDouble(CotizacionMejora::getPrecio).sum());
    }

    /** La mejora en una frase, p. ej. "Payasita (3 horas), en lugar de Payasita (2 horas)". */
    public static String descripcion(CotizacionMejora mejora) {
        return mejora.getNombreMejora() + ", en lugar de " + mejora.getNombreOriginal();
    }

    /** Las mejoras guardadas como se capturan en pantalla (para volver a revisarlas al editar). */
    static List<MejoraServicioDTO> comoSeCapturaron(Collection<CotizacionMejora> mejoras) {
        List<MejoraServicioDTO> dtos = new ArrayList<>();
        if (mejoras == null) return dtos;
        for (CotizacionMejora m : mejoras) {
            if (m == null) continue;
            MejoraServicioDTO dto = new MejoraServicioDTO();
            dto.setServicioOriginalId(m.getServicioOriginal() != null ? m.getServicioOriginal().getId() : null);
            dto.setNombreOriginal(m.getNombreOriginal());
            dto.setServicioMejoraId(m.getServicioMejora() != null ? m.getServicioMejora().getId() : null);
            dto.setNombreMejora(m.getNombreMejora());
            dto.setPrecio(m.getPrecio());
            dtos.add(dto);
        }
        return dtos;
    }

    /**
     * Arma las mejoras de la cotización a partir de lo capturado. Cada una debe cambiar un servicio
     * que incluye el paquete vendido (su copia, que ya debe estar al día con la selección) por otro
     * servicio del catálogo, y cada servicio del paquete se mejora una sola vez.
     *
     * @param yaContratadas servicios que la cotización ya entregaba como mejora: se aceptan aunque hoy
     *                      estén dados de baja o hayan cambiado de categoría, para poder seguir editándola
     * @throws CotizacionException si alguna mejora no es válida
     */
    static List<CotizacionMejora> construir(List<MejoraServicioDTO> dtos, Cotizacion cotizacion,
                                            ServicioRepository servicioRepository, Set<Long> yaContratadas) {
        List<CotizacionMejora> mejoras = new ArrayList<>();
        if (dtos == null || dtos.isEmpty()) return mejoras;

        List<PaqueteCotizado.Incluido> incluidos = PaqueteCotizado.serviciosIncluidos(cotizacion);
        Set<Long> mejorados = new HashSet<>();
        for (MejoraServicioDTO dto : dtos) {
            if (dto == null) continue;
            String nombreCapturado = dto.getNombreOriginal() != null ? dto.getNombreOriginal() : "un servicio del paquete";
            if (dto.getServicioOriginalId() == null) {
                throw new CotizacionException("Una mejora no indica qué servicio del paquete cambia.");
            }
            PaqueteCotizado.Incluido incluido = incluidos.stream()
                .filter(i -> i.servicio() != null && dto.getServicioOriginalId().equals(i.servicio().getId()))
                .findFirst()
                .orElseThrow(() -> new CotizacionException("La mejora de «" + nombreCapturado
                    + "» ya no aplica: el paquete elegido no incluye ese servicio. Quite la mejora o elija otro paquete."));
            if (!mejorados.add(incluido.servicio().getId())) {
                throw new CotizacionException("«" + incluido.nombre() + "» tiene más de una mejora. Deje solo una.");
            }
            if (dto.getServicioMejoraId() == null) {
                throw new CotizacionException("Elija el servicio que se entrega en lugar de «" + incluido.nombre() + "».");
            }
            if (dto.getServicioMejoraId().equals(incluido.servicio().getId())) {
                throw new CotizacionException("La mejora de «" + incluido.nombre() + "» debe cambiarlo por otro servicio.");
            }
            Servicio servicioMejora = servicioRepository.findById(dto.getServicioMejoraId())
                .orElseThrow(() -> new CotizacionException("El servicio con ID " + dto.getServicioMejoraId()
                    + " no existe en el catálogo."));
            boolean yaContratada = yaContratadas.contains(servicioMejora.getId());
            if (servicioMejora.getCategoria() == CategoriaServicio.COMIDA && !yaContratada) {
                throw new CotizacionException("«" + servicioMejora.getNombre()
                    + "» es una comida: la comida se elige con el paquete, no como mejora.");
            }
            if (!servicioMejora.isActivo() && !yaContratada) {
                throw new CotizacionException("«" + servicioMejora.getNombre() + "» ya no se ofrece. Elija otro servicio.");
            }
            if (!Double.isFinite(dto.getPrecio()) || dto.getPrecio() < 0) {
                throw new CotizacionException("La diferencia que se cobra por la mejora de «" + incluido.nombre()
                    + "» no puede ser negativa.");
            }
            if (dto.getPrecio() > PRECIO_MAXIMO) {
                throw new CotizacionException(String.format("La diferencia que se cobra por la mejora de «%s» "
                    + "es demasiado grande (máximo $%,.2f).", incluido.nombre(), PRECIO_MAXIMO));
            }

            CotizacionMejora mejora = new CotizacionMejora();
            mejora.setCotizacion(cotizacion);
            mejora.setServicioOriginal(incluido.servicio());
            mejora.setNombreOriginal(incluido.nombre());
            mejora.setServicioMejora(servicioMejora);
            // Una mejora ya guardada conserva el nombre con que se vendió, aunque el servicio se renombre.
            boolean conservaNombre = yaContratada && dto.getNombreMejora() != null && !dto.getNombreMejora().isBlank();
            mejora.setNombreMejora(conservaNombre ? dto.getNombreMejora().trim() : servicioMejora.getNombre());
            mejora.setPrecio(Dinero.aCentavos(dto.getPrecio()));
            mejoras.add(mejora);
        }
        return mejoras;
    }
}
