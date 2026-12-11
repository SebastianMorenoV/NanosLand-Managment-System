package com.example.negocio.cotizacion.usecase;

import static com.example.negocio.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import com.example.negocio.estadoCuenta.usecase.ConsultarEstadoCuentaUseCase;
import com.example.negocio.exception.CotizacionException;
import com.example.negocio.logistica.usecase.GenerarLogisticaEventoUseCase;
import com.example.negocio.precio.CalcularPrecioPaqueteUseCase;
import com.example.negocio.precio.DescuentoEspecial;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.mycompany.common.dtos.CotizacionDTO;
import com.mycompany.common.dtos.DetalleCotizacionDTO;
import com.mycompany.common.dtos.EstadoCuentaDTO;
import com.mycompany.common.dtos.MejoraServicioDTO;
import com.mycompany.common.mapper.CotizacionMapper;
import com.mycompany.persistencia.dominio.Cliente;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.CotizacionMejora;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.dominio.LogisticaServicio;
import com.mycompany.persistencia.dominio.Pago;
import com.mycompany.persistencia.dominio.Paquete;
import com.mycompany.persistencia.dominio.Servicio;
import com.mycompany.persistencia.enums.CategoriaServicio;
import com.mycompany.persistencia.enums.EstadoCotizacion;
import com.mycompany.persistencia.enums.EstadoEvento;
import com.mycompany.persistencia.enums.EstadoLogistica;
import com.mycompany.persistencia.enums.OrigenLogistica;
import com.mycompany.persistencia.enums.TipoDescuento;
import com.mycompany.persistencia.enums.TurnoEvento;
import com.mycompany.persistencia.repository.CargoExtraRepository;
import com.mycompany.persistencia.repository.ClienteRepository;
import com.mycompany.persistencia.repository.CotizacionRepository;
import com.mycompany.persistencia.repository.DescuentoRepository;
import com.mycompany.persistencia.repository.EventoRepository;
import com.mycompany.persistencia.repository.PagoRepository;
import com.mycompany.persistencia.repository.PaqueteRepository;
import com.mycompany.persistencia.repository.ServicioRepository;
import com.mycompany.persistencia.repository.UsuarioRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Casos límite de las mejoras al paquete y el descuento especial, y lo que los muestra. */
@ExtendWith(MockitoExtension.class)
class AjustesCasosLimiteTest {

    @Mock CotizacionRepository cotizacionRepository;
    @Mock DescuentoRepository descuentoRepository;
    @Mock ClienteRepository clienteRepository;
    @Mock PaqueteRepository paqueteRepository;
    @Mock ServicioRepository servicioRepository;
    @Mock EventoRepository eventoRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock PagoRepository pagoRepository;
    @Mock CargoExtraRepository cargoExtraRepository;

    CrearCotizacionUseCase crear;
    ModificarCotizacionUseCase modificar;

    LocalDate fecha = LocalDate.now().plusDays(15);
    Servicio barbacoa = comida(10, "Barbacoa");
    Servicio pinata = servicio(20, "Piñata", 400, CategoriaServicio.EXTRA);
    Servicio payasita = servicio(21, "Payasita (2 horas)", 0, CategoriaServicio.INCLUIDO);
    Servicio mesero = servicio(22, "Mesero(a)", 500, CategoriaServicio.EXTRA);
    Servicio payasita3 = servicio(30, "Payasita ARCOÍRIS (3 horas) con pintacaritas", 1200, CategoriaServicio.EXTRA);
    Servicio pintacaritas = servicio(31, "Payasita pintacaritas NEÓN (1 hora)", 0, CategoriaServicio.INCLUIDO);
    Servicio kiki = servicio(32, "Show PAYASITO KIKI", 4000, CategoriaServicio.EXTRA);
    Paquete renta = paqueteFijo(1, "Renta de local", 9800);
    Paquete neon = paqueteConTabla(2, "Paquete Neón");

    @BeforeEach
    void setUp() {
        CalcularPrecioPaqueteUseCase precios = new CalcularPrecioPaqueteUseCase(paqueteRepository, cotizacionRepository, descuentoRepository);
        crear = new CrearCotizacionUseCase(cotizacionRepository, clienteRepository, paqueteRepository,
                servicioRepository, eventoRepository, usuarioRepository, precios);
        modificar = new ModificarCotizacionUseCase(cotizacionRepository, clienteRepository, paqueteRepository,
                servicioRepository, eventoRepository, pagoRepository, new GenerarLogisticaEventoUseCase(), precios);
        precio(neon, barbacoa, 100, 26000);
        incluido(neon, payasita, 1);
        incluido(neon, pintacaritas, 1);
        incluido(neon, mesero, 2);

        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setNombre("Ana López");
        lenient().when(clienteRepository.findById(1L)).thenReturn(Optional.of(cliente));
        lenient().when(paqueteRepository.findById(1L)).thenReturn(Optional.of(renta));
        lenient().when(paqueteRepository.findById(2L)).thenReturn(Optional.of(neon));
        for (Servicio s : List.of(barbacoa, pinata, payasita, mesero, payasita3, pintacaritas, kiki)) {
            lenient().when(servicioRepository.findById(s.getId())).thenReturn(Optional.of(s));
        }
        lenient().when(cotizacionRepository.save(any(Cotizacion.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(pagoRepository.findByCotizacionId(50L)).thenReturn(List.of());
    }

    private CotizacionDTO neon(MejoraServicioDTO... mejoras) {
        CotizacionDTO dto = new CotizacionDTO();
        dto.setClienteId(1L);
        dto.setFecha(fecha);
        dto.setTurno(TurnoEvento.MATUTINO);
        dto.setHoraInicio(LocalTime.of(10, 0));
        dto.setHoraFin(LocalTime.of(14, 0));
        dto.setPaqueteId(2L);
        dto.setComidaId(10L);
        dto.setPersonas(100);
        dto.setDetalles(new ArrayList<>());
        dto.setMejoras(List.of(mejoras));
        return dto;
    }

    private static MejoraServicioDTO mejora(long originalId, long mejoraId, double precio) {
        MejoraServicioDTO m = new MejoraServicioDTO();
        m.setServicioOriginalId(originalId);
        m.setServicioMejoraId(mejoraId);
        m.setPrecio(precio);
        return m;
    }

    private static DetalleCotizacionDTO extraDTO(long servicioId, double precio) {
        DetalleCotizacionDTO d = new DetalleCotizacionDTO();
        d.setServicioId(servicioId);
        d.setPrecioUnitario(precio);
        d.setCantidad(1);
        d.setSubtotal(precio);
        return d;
    }

    /** Cotización guardada del Paquete Neón; con copia del paquete si se pide. */
    private Cotizacion existente(EstadoCotizacion estado, boolean conCopia) {
        Cotizacion c = cotizacion(50, neon, barbacoa, 100, 26000.0);
        c.setEstado(estado);
        c.setTotal(26000);
        Cliente cliente = new Cliente();
        cliente.setNombre("Ana López");
        c.setCliente(cliente);
        if (conCopia) PaqueteCotizado.guardarCopia(c);
        Evento e = new Evento();
        e.setId(500L);
        e.setFecha(fecha);
        e.setTurno(TurnoEvento.MATUTINO);
        e.setHoraInicio(LocalTime.of(10, 0));
        e.setHoraFin(LocalTime.of(14, 0));
        e.setEstado(estado == EstadoCotizacion.VIGENTE ? EstadoEvento.CONFIRMADO : EstadoEvento.TENTATIVO);
        e.setCotizacion(c);
        e.setLogisticaServicios(new ArrayList<>());
        c.setEvento(e);
        lenient().when(cotizacionRepository.findById(50L)).thenReturn(Optional.of(c));
        return c;
    }

    private static LogisticaServicio registroDe(Cotizacion c, Servicio s) {
        return c.getEvento().getLogisticaServicios().stream()
                .filter(r -> r.getServicio().getId().equals(s.getId())).findFirst().orElse(null);
    }

    // ── Mejoras y logística ─────────────────────────────────────────────────

    @Test
    void mejorarHaciaOtroServicioDelPaqueteSumaLaCantidad() {
        Cotizacion c = existente(EstadoCotizacion.VIGENTE, true);

        modificar.modificarCotizacion(50L, neon(mejora(21, 31, 300)));

        assertThat(registroDe(c, payasita)).isNull();
        assertThat(registroDe(c, pintacaritas).getCantidad()).isEqualTo(2);
        assertThat(registroDe(c, pintacaritas).getOrigen()).isEqualTo(OrigenLogistica.PAQUETE);
    }

    @Test
    void sePuedenIntercambiarDosServiciosDelPaquete() {
        Cotizacion c = existente(EstadoCotizacion.VIGENTE, true);

        modificar.modificarCotizacion(50L, neon(mejora(21, 31, 0), mejora(31, 21, 0)));

        assertThat(registroDe(c, payasita).getCantidad()).isEqualTo(1);
        assertThat(registroDe(c, pintacaritas).getCantidad()).isEqualTo(1);
        assertThat(c.getTotal()).isEqualTo(26000);
    }

    @Test
    void laMejoraYUnExtraDelMismoServicioVanEnRegistrosAparte() {
        Cotizacion c = existente(EstadoCotizacion.VIGENTE, true);
        CotizacionDTO dto = neon(mejora(21, 30, 350));
        dto.setDetalles(List.of(extraDTO(30, 1200)));

        modificar.modificarCotizacion(50L, dto);

        assertThat(c.getEvento().getLogisticaServicios()).filteredOn(r -> r.getServicio() == payasita3)
                .extracting(LogisticaServicio::getOrigen)
                .containsExactlyInAnyOrder(OrigenLogistica.PAQUETE, OrigenLogistica.EXTRA);
        assertThat(c.getTotal()).isEqualTo(26000 + 350 + 1200);
    }

    @Test
    void quitarLaMejoraDeUnEventoConfirmadoDevuelveElServicioOriginal() {
        Cotizacion c = existente(EstadoCotizacion.VIGENTE, true);
        modificar.modificarCotizacion(50L, neon(mejora(21, 30, 350)));
        assertThat(registroDe(c, payasita3)).isNotNull();
        registroDe(c, mesero).setEstado(EstadoLogistica.CONFIRMADO);
        registroDe(c, mesero).setResponsableTurno("Laura");

        modificar.modificarCotizacion(50L, neon());

        assertThat(registroDe(c, payasita3)).isNull();
        assertThat(registroDe(c, payasita)).isNotNull();
        // Lo demás de la bitácora no se toca.
        assertThat(registroDe(c, mesero).getEstado()).isEqualTo(EstadoLogistica.CONFIRMADO);
        assertThat(registroDe(c, mesero).getResponsableTurno()).isEqualTo("Laura");
        assertThat(c.getTotal()).isEqualTo(26000);
    }

    @Test
    void unaCotizacionAntiguaSinCopiaDelPaqueteAceptaMejoras() {
        Cotizacion c = existente(EstadoCotizacion.BORRADOR, false);

        modificar.modificarCotizacion(50L, neon(mejora(21, 30, 350)));

        assertThat(c.tieneCopiaDelPaquete()).isTrue();
        assertThat(c.getMejoras()).hasSize(1);
        assertThat(c.getTotal()).isEqualTo(26350);
    }

    @Test
    void unaMejoraGuardadaSeConservaAunqueSuServicioCambieDeCategoria() {
        Cotizacion c = existente(EstadoCotizacion.BORRADOR, true);
        modificar.modificarCotizacion(50L, neon(mejora(21, 30, 350)));
        payasita3.setCategoria(CategoriaServicio.COMIDA);
        payasita3.setNombre("Nombre nuevo en el catálogo");

        CotizacionDTO reabierta = CotizacionMapper.toDTOCompleto(c);
        modificar.modificarCotizacion(50L, neon(reabierta.getMejoras().toArray(MejoraServicioDTO[]::new)));

        assertThat(c.getMejoras()).singleElement()
                .extracting(CotizacionMejora::getNombreMejora)
                .isEqualTo("Payasita ARCOÍRIS (3 horas) con pintacaritas");
    }

    @Test
    void unaMejoraNuevaNoPuedeSerUnaComidaNiElMismoServicio() {
        assertThatThrownBy(() -> crear.crearCotizacion(neon(mejora(21, 21, 0))))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("otro servicio");
        assertThatThrownBy(() -> crear.crearCotizacion(neon(mejora(21, 10, 0))))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("comida");
    }

    @Test
    void datosIncompletosODeMasEnLaMejora() {
        MejoraServicioDTO sinOriginal = mejora(21, 30, 350);
        sinOriginal.setServicioOriginalId(null);
        assertThatThrownBy(() -> crear.crearCotizacion(neon(sinOriginal)))
                .isInstanceOf(CotizacionException.class).hasMessageContaining("qué servicio del paquete");

        MejoraServicioDTO sinMejora = mejora(21, 30, 350);
        sinMejora.setServicioMejoraId(null);
        assertThatThrownBy(() -> crear.crearCotizacion(neon(sinMejora)))
                .isInstanceOf(CotizacionException.class).hasMessageContaining("Elija el servicio");

        assertThatThrownBy(() -> crear.crearCotizacion(neon(mejora(21, 30, 2_000_000))))
                .isInstanceOf(CotizacionException.class).hasMessageContaining("demasiado grande");

        when(servicioRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> crear.crearCotizacion(neon(mejora(21, 99, 10))))
                .isInstanceOf(CotizacionException.class).hasMessageContaining("no existe");
    }

    // ── Descuento especial ───────────────────────────────────────────────────

    @Test
    void elDescuentoEspecialNoPuedeDejarLaCotizacionEnCero() {
        CotizacionDTO dto = neon();
        dto.setDescuentoEspecialMotivo("Cortesía");
        dto.setDescuentoEspecialTipo(TipoDescuento.PORCENTAJE);
        dto.setDescuentoEspecialValor(100.0);

        assertThatThrownBy(() -> crear.crearCotizacion(dto))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("$0");
    }

    @Test
    void unaConfirmadaAdmiteElDescuentoSiNoBajaDeLoAbonado() {
        Cotizacion c = existente(EstadoCotizacion.VIGENTE, true);
        Pago pago = new Pago();
        pago.setCantidad(3000);
        when(pagoRepository.findByCotizacionId(50L)).thenReturn(List.of(pago));
        CotizacionDTO dto = neon();
        dto.setDescuentoEspecialMotivo("Conocido");
        dto.setDescuentoEspecialTipo(TipoDescuento.MONTO_FIJO);
        dto.setDescuentoEspecialValor(2000.0);

        modificar.modificarCotizacion(50L, dto);

        assertThat(c.getTotal()).isEqualTo(24000);
        assertThat(c.getEstado()).isEqualTo(EstadoCotizacion.VIGENTE);
    }

    @Test
    void enUnBorradorAlCambiarLaFechaSeRecalculanAmbosDescuentos() {
        Cotizacion c = existente(EstadoCotizacion.BORRADOR, true);
        CotizacionDTO dto = neon();
        dto.setDescuentoEspecialMotivo("Conocido");
        dto.setDescuentoEspecialTipo(TipoDescuento.PORCENTAJE);
        dto.setDescuentoEspecialValor(10.0);
        modificar.modificarCotizacion(50L, dto);
        assertThat(c.getTotal()).isEqualTo(23400);

        // En la fecha nueva toca un descuento automático del 10 % al paquete.
        when(descuentoRepository.findByActivoTrue())
                .thenReturn(List.of(descuento(1, "Entre semana", TipoDescuento.PORCENTAJE, 10)));
        dto.setFecha(fecha.plusDays(1));
        lenient().when(eventoRepository.existsByFechaAndTurnoAndEstadoInAndIdNot(any(), any(), any(), any()))
                .thenReturn(false);
        modificar.modificarCotizacion(50L, dto);

        // Paquete 26,000 − 2,600 = 23,400; especial 10 % de eso = 2,340.
        assertThat(c.getPrecioPaquete()).isEqualTo(23400);
        assertThat(c.getDescuentoEspecialMonto()).isEqualTo(2340);
        assertThat(c.getTotal()).isEqualTo(21060);
    }

    @Test
    void elPrecioPactadoDeUnaCotizacionAntiguaDescuentaMejorasYDescuentoEspecial() {
        Cotizacion c = existente(EstadoCotizacion.BORRADOR, true);
        modificar.modificarCotizacion(50L, neon(mejora(21, 30, 350)));
        DescuentoEspecial.guardarEn(c, "Conocido", TipoDescuento.MONTO_FIJO, 1000.0, 1000);
        c.setTotal(26000 + 350 - 1000);
        c.setPrecioPaquete(null);

        assertThat(CalcularPrecioPaqueteUseCase.precioPactado(c)).isEqualTo(26000);
    }

    @Test
    void elTotalDeLaPantallaEsElMismoQueElGuardado() {
        CotizacionDTO dto = neon(mejora(21, 30, 350));
        dto.setDetalles(List.of(extraDTO(20, 400)));
        dto.setDescuentoEspecialMotivo("Conocido");
        dto.setDescuentoEspecialTipo(TipoDescuento.PORCENTAJE);
        dto.setDescuentoEspecialValor(12.5);

        CotizacionDTO guardada = crear.crearCotizacion(dto);
        TotalCotizacion pantalla = new CalcularTotalCotizacionUseCase()
                .ejecutar(26000, dto.getDetalles(), dto.getMejoras(), TipoDescuento.PORCENTAJE, 12.5);

        assertThat(guardada.getTotal()).isEqualTo(pantalla.total());
        assertThat(guardada.getDescuentoEspecialMonto()).isEqualTo(pantalla.descuentoEspecial());
    }

    // ── Lo que lo muestra ────────────────────────────────────────────────────

    private Cotizacion conAjustes() {
        Cotizacion c = existente(EstadoCotizacion.VIGENTE, true);
        CotizacionDTO dto = neon(mejora(21, 30, 350));
        dto.setDetalles(List.of(extraDTO(20, 400)));
        dto.setDescuentoEspecialMotivo("Conocido de la familia");
        dto.setDescuentoEspecialTipo(TipoDescuento.PORCENTAJE);
        dto.setDescuentoEspecialValor(10.0);
        modificar.modificarCotizacion(50L, dto);
        return c; // 26,000 + 400 + 350 = 26,750; −2,675 = 24,075
    }

    @Test
    void elComprobanteCuadraSubtotalDescuentosYTotal() throws Exception {
        conAjustes();
        byte[] pdf = new GenerarComprobanteUseCase(cotizacionRepository, pagoRepository).generarComprobante(50L);

        PdfReader reader = new PdfReader(pdf);
        String texto = new PdfTextExtractor(reader).getTextFromPage(1).replaceAll("\\s+", " ");
        reader.close();

        assertThat(texto).contains("Mejora: Payasita ARCOÍRIS (3 horas) con pintacaritas, en lugar de Payasita (2 horas)");
        assertThat(texto).contains("SUBTOTAL: $26,750.00");
        assertThat(texto).contains("DESC. ESPECIAL: -$2,675.00 (Conocido de la familia (10%))");
        assertThat(texto).contains("TOTAL: $24,075.00");
    }

    @Test
    void elEstadoDeCuentaLlevaLasMejorasYElDescuento() {
        Cotizacion c = conAjustes();
        when(eventoRepository.findById(500L)).thenReturn(Optional.of(c.getEvento()));
        when(cargoExtraRepository.findByEventoId(500L)).thenReturn(List.of());

        EstadoCuentaDTO ec = new ConsultarEstadoCuentaUseCase(eventoRepository, pagoRepository, cargoExtraRepository)
                .generarEstadoCuenta(500L);

        assertThat(ec.getMejoras()).singleElement().satisfies(m -> {
            assertThat(m.getNombreMejora()).isEqualTo("Payasita ARCOÍRIS (3 horas) con pintacaritas");
            assertThat(m.getNombreOriginal()).isEqualTo("Payasita (2 horas)");
            assertThat(m.getPrecio()).isEqualTo(350);
        });
        assertThat(ec.getTotalMejoras()).isEqualTo(350);
        assertThat(ec.getDescuentoEspecialDescripcion()).isEqualTo("Conocido de la familia (10%)");
        assertThat(ec.getDescuentoEspecialMonto()).isEqualTo(2675);
        // Lo que se muestra cuadra con el total: paquete + extras + mejoras − descuento.
        assertThat(ec.getPrecioPaqueteBase() + ec.getTotalServiciosExtrasOriginales() + ec.getTotalMejoras()
                - ec.getDescuentoEspecialMonto()).isEqualTo(ec.getGranTotal());
        assertThat(ec.getGranTotal()).isEqualTo(24075);
    }

    @Test
    void alAbrirLaCotizacionTraeLoQueIncluiaElPaqueteYSusMejoras() {
        Cotizacion c = conAjustes();
        payasita.setNombre("Payasita renombrada en el catálogo");

        CotizacionDTO dto = CotizacionMapper.toDTOCompleto(c);

        assertThat(dto.getServiciosIncluidos()).extracting(i -> i.getServicio().getNombre() + " x" + i.getCantidad())
                .containsExactly("Payasita (2 horas) x1", "Payasita pintacaritas NEÓN (1 hora) x1", "Mesero(a) x2");
        assertThat(dto.getMejoras()).singleElement().satisfies(m -> {
            assertThat(m.getServicioOriginalId()).isEqualTo(21L);
            assertThat(m.getServicioMejoraId()).isEqualTo(30L);
            assertThat(m.getPrecio()).isEqualTo(350);
        });
        assertThat(dto.getDescuentoEspecialTipo()).isEqualTo(TipoDescuento.PORCENTAJE);
        assertThat(dto.getDescuentoEspecialValor()).isEqualTo(10.0);
        assertThat(dto.getDescuentoEspecialMonto()).isEqualTo(2675);
        // La lista de cotizaciones no necesita esto (y se ahorra dos consultas por cotización).
        assertThat(CotizacionMapper.toDTO(c).getMejoras()).isNull();
    }
}
