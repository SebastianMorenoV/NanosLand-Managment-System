package com.example.negocio.bitacora.usecase;

import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.AnotacionBitacoraDTO;
import com.mycompany.common.mapper.AnotacionBitacoraMapper;
import com.mycompany.persistencia.dominio.AnotacionBitacora;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.Usuario;
import com.mycompany.persistencia.enums.EtiquetaBitacora;
import com.mycompany.persistencia.enums.RolUsuario;
import com.mycompany.persistencia.repository.AnotacionBitacoraRepository;
import com.mycompany.persistencia.repository.CotizacionRepository;
import com.mycompany.persistencia.repository.UsuarioRepository;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bitácora de eventos: anotaciones privadas sobre cada evento (cómo eran los
 * anfitriones, qué proveedores llevaron, qué pasó) para acordarse después.
 * Todos los usuarios la leen y escriben, antes o después del evento. Solo quien
 * escribió una anotación, o el dueño, la puede corregir o borrar.
 * <p>
 * Nada de esto sale en el contrato, el comprobante ni otro documento.
 */
@Service
@RequiredArgsConstructor
public class BitacoraEventosUseCase {

    private final AnotacionBitacoraRepository anotacionRepository;
    private final CotizacionRepository cotizacionRepository;
    private final UsuarioRepository usuarioRepository;

    /** Anotaciones de un evento (por su cotización), la más reciente primero. */
    @Transactional(readOnly = true)
    public List<AnotacionBitacoraDTO> deCotizacion(Long cotizacionId) {
        if (cotizacionId == null) {
            return List.of();
        }
        return AnotacionBitacoraMapper.toDTOList(anotacionRepository.findDeCotizacion(cotizacionId));
    }

    @Transactional(readOnly = true)
    public long contar(Long cotizacionId) {
        return cotizacionId == null ? 0 : anotacionRepository.countByCotizacionId(cotizacionId);
    }

    /**
     * Anotaciones de los otros eventos de un cliente: lo que se sabe de él antes de
     * atenderlo de nuevo.
     *
     * @param excluirCotizacionId la cotización que se está viendo, o nulo si es nueva
     */
    @Transactional(readOnly = true)
    public List<AnotacionBitacoraDTO> delCliente(Long clienteId, Long excluirCotizacionId) {
        if (clienteId == null) {
            return List.of();
        }
        return AnotacionBitacoraMapper.toDTOList(
                anotacionRepository.findDelCliente(clienteId, excluirCotizacionId));
    }

    @Transactional(readOnly = true)
    public long contarDelCliente(Long clienteId, Long excluirCotizacionId) {
        return clienteId == null ? 0 : anotacionRepository.contarDelCliente(clienteId, excluirCotizacionId);
    }

    /**
     * Toda la bitácora, la más reciente primero. Filtra por etiqueta (nula: todas) y por
     * texto, que se busca en la anotación, el cliente, el festejado, el folio y el autor,
     * sin importar mayúsculas ni acentos.
     */
    @Transactional(readOnly = true)
    public List<AnotacionBitacoraDTO> buscar(String texto, EtiquetaBitacora etiqueta) {
        String buscado = normalizar(texto);
        return AnotacionBitacoraMapper.toDTOList(anotacionRepository.findTodas()).stream()
                .filter(a -> etiqueta == null || a.getEtiqueta() == etiqueta)
                .filter(a -> buscado.isEmpty() || coincide(a, buscado))
                .toList();
    }

    @Transactional
    public AnotacionBitacoraDTO agregar(Long cotizacionId, EtiquetaBitacora etiqueta, String texto, Long usuarioId) {
        String limpio = validarTexto(texto);
        Usuario autor = usuario(usuarioId);
        if (cotizacionId == null) {
            throw new CotizacionException("Debe indicar el evento de la anotación.");
        }
        Cotizacion cotizacion = cotizacionRepository.findById(cotizacionId)
                .orElseThrow(() -> new CotizacionException("No existe el evento indicado."));

        AnotacionBitacora anotacion = new AnotacionBitacora();
        anotacion.setCotizacion(cotizacion);
        anotacion.setTexto(limpio);
        anotacion.setEtiqueta(etiqueta);
        anotacion.setAutor(autor);
        anotacion.setFechaHora(LocalDateTime.now());
        return AnotacionBitacoraMapper.toDTO(anotacionRepository.save(anotacion));
    }

    @Transactional
    public AnotacionBitacoraDTO editar(Long anotacionId, EtiquetaBitacora etiqueta, String texto, Long usuarioId) {
        String limpio = validarTexto(texto);
        AnotacionBitacora anotacion = anotacionQueSePuedeModificar(anotacionId, usuarioId);
        anotacion.setTexto(limpio);
        anotacion.setEtiqueta(etiqueta);
        anotacion.setFechaEdicion(LocalDateTime.now());
        return AnotacionBitacoraMapper.toDTO(anotacionRepository.save(anotacion));
    }

    @Transactional
    public void borrar(Long anotacionId, Long usuarioId) {
        anotacionRepository.delete(anotacionQueSePuedeModificar(anotacionId, usuarioId));
    }

    /** Si el usuario puede corregir o borrar la anotación: la escribió él, o es el dueño. */
    public static boolean puedeModificar(AnotacionBitacoraDTO anotacion, Long usuarioId, boolean esDueno) {
        return anotacion != null && usuarioId != null
                && (esDueno || Objects.equals(anotacion.getAutorId(), usuarioId));
    }

    private AnotacionBitacora anotacionQueSePuedeModificar(Long anotacionId, Long usuarioId) {
        Usuario usuario = usuario(usuarioId);
        if (anotacionId == null) {
            throw new CotizacionException("Debe indicar la anotación.");
        }
        AnotacionBitacora anotacion = anotacionRepository.findById(anotacionId)
                .orElseThrow(() -> new CotizacionException("La anotación ya no existe."));
        boolean esAutor = anotacion.getAutor() != null && Objects.equals(anotacion.getAutor().getId(), usuario.getId());
        if (!esAutor && usuario.getRol() != RolUsuario.DUEÑO) {
            throw new CotizacionException("Solo quien escribió la anotación o el dueño la pueden cambiar.");
        }
        return anotacion;
    }

    private Usuario usuario(Long usuarioId) {
        if (usuarioId == null) {
            throw new CotizacionException("Inicie sesión para escribir en la bitácora.");
        }
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new CotizacionException("Inicie sesión para escribir en la bitácora."));
    }

    private static String validarTexto(String texto) {
        String limpio = texto == null ? "" : texto.strip();
        if (limpio.isEmpty()) {
            throw new CotizacionException("Escriba la anotación.");
        }
        if (limpio.length() > AnotacionBitacora.LARGO_MAXIMO) {
            throw new CotizacionException("La anotación es muy larga: máximo "
                    + AnotacionBitacora.LARGO_MAXIMO + " caracteres.");
        }
        return limpio;
    }

    private static boolean coincide(AnotacionBitacoraDTO a, String buscado) {
        return Stream.of(a.getTexto(), a.getClienteNombre(), a.getNombreFestejado(), a.getFolio(), a.getAutorNombre())
                .anyMatch(campo -> normalizar(campo).contains(buscado));
    }

    /** Minúsculas y sin acentos, para que "lucia" encuentre "Lucía". */
    static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
