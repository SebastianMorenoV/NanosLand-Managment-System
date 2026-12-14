package com.example.negocio.bitacora;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.negocio.bitacora.usecase.BitacoraEventosUseCase;
import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.AnotacionBitacoraDTO;
import com.mycompany.persistencia.dominio.AnotacionBitacora;
import com.mycompany.persistencia.dominio.Cliente;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.dominio.Usuario;
import com.mycompany.persistencia.enums.EstadoCotizacion;
import com.mycompany.persistencia.enums.EtiquetaBitacora;
import com.mycompany.persistencia.enums.RolUsuario;
import com.mycompany.persistencia.repository.AnotacionBitacoraRepository;
import com.mycompany.persistencia.repository.CotizacionRepository;
import com.mycompany.persistencia.repository.UsuarioRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BitacoraEventosUseCaseTest {

    @Mock AnotacionBitacoraRepository anotacionRepository;
    @Mock CotizacionRepository cotizacionRepository;
    @Mock UsuarioRepository usuarioRepository;

    BitacoraEventosUseCase bitacora;

    Usuario dueno = usuario(1, "lluvia@nanosland.com", RolUsuario.DUEÑO);
    Usuario admin = usuario(2, "caro@nanosland.com", RolUsuario.ADMINISTRADOR);
    Usuario otroAdmin = usuario(3, "beto@nanosland.com", RolUsuario.ADMINISTRADOR);
    Cotizacion cotizacion = cotizacion(10L, "COT-0010", "Patricia Soto", "Lucía", LocalDate.of(2026, 3, 14));

    @BeforeEach
    void setUp() {
        bitacora = new BitacoraEventosUseCase(anotacionRepository, cotizacionRepository, usuarioRepository);
        lenient().when(usuarioRepository.findById(1L)).thenReturn(Optional.of(dueno));
        lenient().when(usuarioRepository.findById(2L)).thenReturn(Optional.of(admin));
        lenient().when(usuarioRepository.findById(3L)).thenReturn(Optional.of(otroAdmin));
        lenient().when(cotizacionRepository.findById(10L)).thenReturn(Optional.of(cotizacion));
        lenient().when(anotacionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void agregaLaAnotacionConSuAutorYFecha() {
        AnotacionBitacoraDTO dto = bitacora.agregar(10L, EtiquetaBitacora.ANFITRIONES,
                "  La mamá muy exigente con la decoración.  ", 2L);

        assertThat(dto.getTexto()).isEqualTo("La mamá muy exigente con la decoración.");
        assertThat(dto.getEtiqueta()).isEqualTo(EtiquetaBitacora.ANFITRIONES);
        assertThat(dto.getAutorTexto()).isEqualTo("caro");
        assertThat(dto.getFechaHora()).isNotNull();
        assertThat(dto.getFechaEdicion()).isNull();
        assertThat(dto.getFolio()).isEqualTo("COT-0010");
        assertThat(dto.getClienteNombre()).isEqualTo("Patricia Soto");
        assertThat(dto.getEventoTexto()).isEqualTo("Fiesta de Lucía · 14 mar 2026");
    }

    @Test
    void laEtiquetaEsOpcional() {
        AnotacionBitacoraDTO dto = bitacora.agregar(10L, null, "Trajeron su propio payaso.", 2L);

        assertThat(dto.getEtiqueta()).isNull();
    }

    @Test
    void noGuardaUnaAnotacionVaciaNiMuyLarga() {
        assertThatThrownBy(() -> bitacora.agregar(10L, null, "   ", 2L))
                .isInstanceOf(CotizacionException.class).hasMessage("Escriba la anotación.");
        assertThatThrownBy(() -> bitacora.agregar(10L, null, "x".repeat(AnotacionBitacora.LARGO_MAXIMO + 1), 2L))
                .isInstanceOf(CotizacionException.class).hasMessageContaining("máximo 2000");
        verify(anotacionRepository, never()).save(any());
    }

    @Test
    void sinSesionNoSeEscribe() {
        assertThatThrownBy(() -> bitacora.agregar(10L, null, "Hola", null))
                .isInstanceOf(CotizacionException.class).hasMessageContaining("Inicie sesión");
    }

    @Test
    void elAutorPuedeCorregirSuAnotacion() {
        AnotacionBitacora existente = anotacion(5L, admin, "Pastel de Pastelería X");
        when(anotacionRepository.findById(5L)).thenReturn(Optional.of(existente));

        AnotacionBitacoraDTO dto = bitacora.editar(5L, EtiquetaBitacora.PROVEEDORES, "Pastel de Pastelería Y", 2L);

        assertThat(dto.getTexto()).isEqualTo("Pastel de Pastelería Y");
        assertThat(dto.getEtiqueta()).isEqualTo(EtiquetaBitacora.PROVEEDORES);
        assertThat(dto.getFechaEdicion()).isNotNull();
        assertThat(dto.getAutorTexto()).isEqualTo("caro");
    }

    @Test
    void otroUsuarioNoPuedeCambiarlaPeroElDuenoSi() {
        AnotacionBitacora existente = anotacion(5L, admin, "Llegaron tarde");
        when(anotacionRepository.findById(5L)).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> bitacora.editar(5L, null, "Cambio", 3L))
                .isInstanceOf(CotizacionException.class)
                .hasMessage("Solo quien escribió la anotación o el dueño la pueden cambiar.");
        assertThatThrownBy(() -> bitacora.borrar(5L, 3L))
                .isInstanceOf(CotizacionException.class);
        verify(anotacionRepository, never()).delete(any());

        bitacora.borrar(5L, 1L);
        verify(anotacionRepository).delete(existente);
    }

    @Test
    void laDeUnUsuarioEliminadoSoloLaCambiaElDueno() {
        AnotacionBitacora huerfana = anotacion(6L, null, "Sin autor");
        when(anotacionRepository.findById(6L)).thenReturn(Optional.of(huerfana));

        assertThatThrownBy(() -> bitacora.borrar(6L, 2L)).isInstanceOf(CotizacionException.class);
        bitacora.borrar(6L, 1L);
        verify(anotacionRepository).delete(huerfana);
        assertThat(bitacora.deCotizacion(null)).isEmpty();
    }

    @Test
    void puedeModificarSoloElAutorOElDueno() {
        AnotacionBitacoraDTO dto = new AnotacionBitacoraDTO();
        dto.setAutorId(2L);

        assertThat(BitacoraEventosUseCase.puedeModificar(dto, 2L, false)).isTrue();
        assertThat(BitacoraEventosUseCase.puedeModificar(dto, 3L, false)).isFalse();
        assertThat(BitacoraEventosUseCase.puedeModificar(dto, 1L, true)).isTrue();
        assertThat(BitacoraEventosUseCase.puedeModificar(dto, null, true)).isFalse();
    }

    @Test
    void lasDelClienteNoIncluyenLaCotizacionQueSeEstaViendo() {
        when(anotacionRepository.contarDelCliente(7L, 10L)).thenReturn(3L);

        assertThat(bitacora.contarDelCliente(7L, 10L)).isEqualTo(3);
        assertThat(bitacora.contarDelCliente(null, 10L)).isZero();
        assertThat(bitacora.delCliente(null, null)).isEmpty();
    }

    @Test
    void buscaSinImportarAcentosNiMayusculasYFiltraPorEtiqueta() {
        Cotizacion otra = cotizacion(11L, "COT-0011", "Mario Ruiz", "Thiago", LocalDate.of(2026, 6, 2));
        AnotacionBitacora a1 = anotacion(1L, admin, "El papá pidió factura a última hora");
        a1.setEtiqueta(EtiquetaBitacora.ANFITRIONES);
        AnotacionBitacora a2 = anotacion(2L, dueno, "Pastel de Pastelería Dulce Ángel");
        a2.setEtiqueta(EtiquetaBitacora.PROVEEDORES);
        a2.setCotizacion(otra);
        when(anotacionRepository.findTodas()).thenReturn(List.of(a1, a2));

        assertThat(bitacora.buscar("ULTIMA", null)).extracting(AnotacionBitacoraDTO::getId).containsExactly(1L);
        assertThat(bitacora.buscar("angel", null)).extracting(AnotacionBitacoraDTO::getId).containsExactly(2L);
        assertThat(bitacora.buscar("lucia", null)).extracting(AnotacionBitacoraDTO::getId).containsExactly(1L);
        assertThat(bitacora.buscar("ruiz", null)).extracting(AnotacionBitacoraDTO::getId).containsExactly(2L);
        assertThat(bitacora.buscar("COT-0010", null)).extracting(AnotacionBitacoraDTO::getId).containsExactly(1L);
        assertThat(bitacora.buscar("", EtiquetaBitacora.PROVEEDORES)).extracting(AnotacionBitacoraDTO::getId).containsExactly(2L);
        assertThat(bitacora.buscar(null, null)).hasSize(2);
        assertThat(bitacora.buscar("pastel", EtiquetaBitacora.ANFITRIONES)).isEmpty();
    }

    @Test
    void conservaLaAnotacionAunqueSeElimineElBorrador() {
        Cotizacion eliminada = cotizacion(12L, "COT-0012", "Ana Gil", null, null);
        eliminada.setEstado(EstadoCotizacion.ELIMINADA);
        eliminada.setEvento(null);
        AnotacionBitacora a = anotacion(9L, null, "Regateó mucho y no cerró");
        a.setCotizacion(eliminada);
        when(anotacionRepository.findTodas()).thenReturn(List.of(a));

        AnotacionBitacoraDTO dto = bitacora.buscar("", null).get(0);
        assertThat(dto.getEventoTexto()).isEqualTo("Evento de Ana Gil · cotización eliminada");
        assertThat(dto.getAutorTexto()).isEqualTo("Usuario eliminado");
    }

    private static Usuario usuario(long id, String correo, RolUsuario rol) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setCorreo(correo);
        u.setRol(rol);
        return u;
    }

    private static Cotizacion cotizacion(Long id, String folio, String cliente, String festejado, LocalDate fecha) {
        Cliente c = new Cliente();
        c.setId(id + 100);
        c.setNombre(cliente);
        Cotizacion cot = new Cotizacion();
        cot.setId(id);
        cot.setFolio(folio);
        cot.setCliente(c);
        cot.setEstado(EstadoCotizacion.VIGENTE);
        Evento e = new Evento();
        e.setNombreFestejado(festejado);
        e.setFecha(fecha);
        cot.setEvento(e);
        return cot;
    }

    private AnotacionBitacora anotacion(Long id, Usuario autor, String texto) {
        AnotacionBitacora a = new AnotacionBitacora();
        a.setId(id);
        a.setAutor(autor);
        a.setTexto(texto);
        a.setCotizacion(cotizacion);
        a.setFechaHora(LocalDateTime.of(2026, 3, 14, 21, 40));
        return a;
    }
}
