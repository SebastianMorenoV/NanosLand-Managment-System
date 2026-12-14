package com.example.negocio.cotizacion.usecase;

import static com.example.negocio.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.negocio.exception.CotizacionException;
import com.example.negocio.logistica.usecase.GenerarLogisticaEventoUseCase;
import com.example.negocio.precio.CalcularPrecioPaqueteUseCase;
import com.mycompany.common.dtos.CotizacionDTO;
import com.mycompany.common.dtos.DetalleCotizacionDTO;
import com.mycompany.common.dtos.MejoraServicioDTO;
import com.mycompany.persistencia.dominio.Cliente;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.CotizacionMejora;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.dominio.LogisticaServicio;
import com.mycompany.persistencia.dominio.Paquete;
import com.mycompany.persistencia.dominio.Servicio;
import com.mycompany.persistencia.enums.CategoriaServicio;
import com.mycompany.persistencia.enums.EstadoCotizacion;
import com.mycompany.persistencia.enums.EstadoEvento;
import com.mycompany.persistencia.enums.OrigenLogistica;
import com.mycompany.persistencia.enums.TipoDescuento;
import com.mycompany.persistencia.enums.TurnoEvento;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Mejoras a los servicios incluidos del paquete y descuento especial de una cotización. */
@ExtendWith(MockitoExtension.class)
class MejorasYDescuentoEspecialTest {

    @Mock CotizacionRepository cotizacionRepository;
    @Mock DescuentoRepository descuentoRepository;
    @Mock ClienteRepository clienteRepository;
    @Mock PaqueteRepository paqueteRepository;
    @Mock ServicioRepository servicioRepository;
    @Mock EventoRepository eventoRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock PagoRepository pagoRepository;

    CrearCotizacionUseCase crear;
    ModificarCotizacionUseCase modificar;

    LocalDate fecha = LocalDate.now().plusDays(15);
    Servicio barbacoa = comida(10, "Barbacoa");
    Servicio pinata = servicio(20, "Piñata", 400, CategoriaServicio.EXTRA);
    Servicio payasita = servicio(21, "Payasita (2 horas)", 0, CategoriaServicio.INCLUIDO);
    Servicio mesero = servicio(22, "Mesero(a)", 500, CategoriaServicio.EXTRA);
    Servicio payasita3 = servicio(30, "Payasita ARCOÍRIS (3 horas) con pintacaritas", 1200, CategoriaServicio.EXTRA);
    Servicio pintacaritas = servicio(31, "Payasita pintacaritas NEÓN (1 hora)", 0, CategoriaServicio.INCLUIDO);
    Paquete renta = paqueteFijo(1, "Renta de local", 9800);
    Paquete full = paqueteConTabla(2, "Paquete Full");

    @BeforeEach
    void setUp() {
        CalcularPrecioPaqueteUseCase precios = new CalcularPrecioPaqueteUseCase(paqueteRepository, cotizacionRepository, descuentoRepository);
        crear = new CrearCotizacionUseCase(cotizacionRepository, clienteRepository, paqueteRepository,
                servicioRepository, eventoRepository, usuarioRepository, precios);
        modificar = new ModificarCotizacionUseCase(cotizacionRepository, clienteRepository, paqueteRepository,
                servicioRepository, eventoRepository, pagoRepository, new GenerarLogisticaEventoUseCase(), precios);
        precio(full, barbacoa, 100, 23800);
        incluido(full, payasita, 1);
        incluido(full, mesero, 2);

        Cliente cliente = new Cliente();
        cliente.setId(1L);
        lenient().when(clienteRepository.findById(1L)).thenReturn(Optional.of(cliente));
        lenient().when(paqueteRepository.findById(1L)).thenReturn(Optional.of(renta));
        lenient().when(paqueteRepository.findById(2L)).thenReturn(Optional.of(full));
        for (Servicio s : List.of(barbacoa, pinata, payasita, mesero, payasita3, pintacaritas)) {
            lenient().when(servicioRepository.findById(s.getId())).thenReturn(Optional.of(s));
        }
        lenient().when(cotizacionRepository.save(any(Cotizacion.class))).thenAnswer(i -> i.getArgument(0));
    }

    private CotizacionDTO dto(long paqueteId, Long comidaId, Integer personas, DetalleCotizacionDTO... extras) {
        CotizacionDTO dto = new CotizacionDTO();
        dto.setClienteId(1L);
        dto.setFecha(fecha);
        dto.setTurno(TurnoEvento.MATUTINO);
        dto.setHoraInicio(LocalTime.of(10, 0));
        dto.setHoraFin(LocalTime.of(14, 30));
        dto.setPaqueteId(paqueteId);
        dto.setComidaId(comidaId);
        dto.setPersonas(personas);
        dto.setDetalles(List.of(extras));
        return dto;
    }

    private CotizacionDTO full(DetalleCotizacionDTO... extras) {
        return dto(2, 10L, 100, extras);
    }

    private static DetalleCotizacionDTO extraDTO(long servicioId, double precio) {
        DetalleCotizacionDTO d = new DetalleCotizacionDTO();
        d.setServicioId(servicioId);
        d.setPrecioUnitario(precio);
        d.setCantidad(1);
        d.setSubtotal(precio);
        return d;
    }

    private static MejoraServicioDTO mejora(long originalId, long mejoraId, double precio) {
        MejoraServicioDTO m = new MejoraServicioDTO();
        m.setServicioOriginalId(originalId);
        m.setServicioMejoraId(mejoraId);
        m.setPrecio(precio);
        return m;
    }

    private static CotizacionDTO conDescuento(CotizacionDTO dto, String motivo, TipoDescuento tipo, Double valor) {
        dto.setDescuentoEspecialMotivo(motivo);
        dto.setDescuentoEspecialTipo(tipo);
        dto.setDescuentoEspecialValor(valor);
        return dto;
    }

    private Cotizacion creada() {
        ArgumentCaptor<Cotizacion> captor = ArgumentCaptor.forClass(Cotizacion.class);
        verify(cotizacionRepository).save(captor.capture());
        return captor.getValue();
    }

    /** Cotización ya guardada del Paquete Full con su copia del paquete. */
    private Cotizacion existente(EstadoCotizacion estado) {
        Cotizacion c = cotizacion(50, full, barbacoa, 100, 23800.0);
        c.setEstado(estado);
        c.setTotal(23800);
        PaqueteCotizado.guardarCopia(c);
        Evento e = new Evento();
        e.setId(500L);
        e.setFecha(fecha);
        e.setTurno(TurnoEvento.MATUTINO);
        e.setEstado(estado == EstadoCotizacion.VIGENTE ? EstadoEvento.CONFIRMADO : EstadoEvento.TENTATIVO);
        e.setCotizacion(c);
        e.setLogisticaServicios(new ArrayList<>());
        c.setEvento(e);
        lenient().when(cotizacionRepository.findById(50L)).thenReturn(Optional.of(c));
        return c;
    }

    // ── Mejoras ──────────────────────────────────────────────────────────────

    @Test
    void laMejoraCobraSoloLaDiferenciaAcordada() {
        CotizacionDTO dto = full(extraDTO(20, 400));
        dto.setMejoras(List.of(mejora(21, 30, 350)));

        crear.crearCotizacion(dto);

        Cotizacion c = creada();
        assertThat(c.getTotal()).isEqualTo(23800 + 400 + 350);
        assertThat(c.getPrecioPaquete()).isEqualTo(23800);
        assertThat(c.getMejoras()).singleElement().satisfies(m -> {
            assertThat(m.getServicioOriginal()).isSameAs(payasita);
            assertThat(m.getNombreOriginal()).isEqualTo("Payasita (2 horas)");
            assertThat(m.getServicioMejora()).isSameAs(payasita3);
            assertThat(m.getNombreMejora()).isEqualTo("Payasita ARCOÍRIS (3 horas) con pintacaritas");
            assertThat(m.getPrecio()).isEqualTo(350);
            assertThat(m.getCotizacion()).isSameAs(c);
        });
    }

    @Test
    void laMejoraPuedeSerAUnServicioIncluidoDeOtroPaqueteYSinCosto() {
        CotizacionDTO dto = full();
        dto.setMejoras(List.of(mejora(21, 31, 0)));

        crear.crearCotizacion(dto);

        assertThat(creada().getTotal()).isEqualTo(23800);
    }

    @Test
    void soloSeMejoraLoQueIncluyeElPaquete() {
        CotizacionDTO dto = dto(1, null, null);
        dto.setMejoras(List.of(mejora(21, 30, 350)));

        assertThatThrownBy(() -> crear.crearCotizacion(dto))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("no incluye ese servicio");
    }

    @Test
    void unServicioDelPaqueteSeMejoraUnaSolaVez() {
        CotizacionDTO dto = full();
        dto.setMejoras(List.of(mejora(21, 30, 350), mejora(21, 31, 0)));

        assertThatThrownBy(() -> crear.crearCotizacion(dto))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("más de una mejora");
    }

    @Test
    void laComidaNoEsUnaMejora() {
        CotizacionDTO dto = full();
        dto.setMejoras(List.of(mejora(21, 10, 100)));

        assertThatThrownBy(() -> crear.crearCotizacion(dto))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("comida");
    }

    @Test
    void laDiferenciaNoPuedeSerNegativa() {
        CotizacionDTO dto = full();
        dto.setMejoras(List.of(mejora(21, 30, -50)));

        assertThatThrownBy(() -> crear.crearCotizacion(dto))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("negativa");
    }

    @Test
    void unServicioDadoDeBajaNoSeOfreceComoMejoraNueva() {
        payasita3.setActivo(false);
        CotizacionDTO dto = full();
        dto.setMejoras(List.of(mejora(21, 30, 350)));

        assertThatThrownBy(() -> crear.crearCotizacion(dto))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("ya no se ofrece");
    }

    @Test
    void alEditarSinMejorasEnElDtoSeConservanLasQueTenia() {
        Cotizacion c = existente(EstadoCotizacion.BORRADOR);
        CotizacionDTO conMejora = full();
        conMejora.setMejoras(List.of(mejora(21, 30, 350)));
        modificar.modificarCotizacion(50L, conMejora);
        payasita3.setActivo(false); // ya contratada: se acepta aunque se haya dado de baja

        modificar.modificarCotizacion(50L, full()); // mejoras = null

        assertThat(c.getMejoras()).extracting(CotizacionMejora::getPrecio).containsExactly(350.0);
        assertThat(c.getTotal()).isEqualTo(24150);
    }

    @Test
    void alEditarConListaVaciaSeQuitanLasMejoras() {
        Cotizacion c = existente(EstadoCotizacion.BORRADOR);
        CotizacionDTO conMejora = full();
        conMejora.setMejoras(List.of(mejora(21, 30, 350)));
        modificar.modificarCotizacion(50L, conMejora);

        CotizacionDTO sinMejoras = full();
        sinMejoras.setMejoras(List.of());
        modificar.modificarCotizacion(50L, sinMejoras);

        assertThat(c.getMejoras()).isEmpty();
        assertThat(c.getTotal()).isEqualTo(23800);
    }

    @Test
    void alCambiarAUnPaqueteQueNoIncluyeElServicioLaMejoraYaNoAplica() {
        existente(EstadoCotizacion.BORRADOR);
        CotizacionDTO aRenta = dto(1, null, null);
        aRenta.setMejoras(List.of(mejora(21, 30, 350)));

        assertThatThrownBy(() -> modificar.modificarCotizacion(50L, aRenta))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("ya no aplica");
    }

    @Test
    void enLaLogisticaVaElServicioMejoradoEnLugarDelIncluido() {
        Cotizacion c = existente(EstadoCotizacion.VIGENTE);
        lenient().when(pagoRepository.findByCotizacionId(50L)).thenReturn(List.of());
        CotizacionDTO dto = full();
        dto.setMejoras(List.of(mejora(21, 30, 350)));

        modificar.modificarCotizacion(50L, dto);

        List<LogisticaServicio> registros = c.getEvento().getLogisticaServicios();
        assertThat(registros).extracting(r -> r.getServicio().getNombre())
                .contains("Payasita ARCOÍRIS (3 horas) con pintacaritas", "Mesero(a)", "Barbacoa")
                .doesNotContain("Payasita (2 horas)");
        assertThat(registros).filteredOn(r -> r.getServicio() == payasita3)
                .singleElement().extracting(LogisticaServicio::getOrigen).isEqualTo(OrigenLogistica.PAQUETE);
        // Lo que incluía el paquete al venderse no cambia: la mejora va aparte.
        assertThat(PaqueteCotizado.serviciosIncluidos(c)).extracting(PaqueteCotizado.Incluido::nombre)
                .containsExactly("Payasita (2 horas)", "Mesero(a)");
    }

    // ── Descuento especial ───────────────────────────────────────────────────

    @Test
    void elDescuentoEspecialPorPorcentajeSeAplicaAlSubtotal() {
        CotizacionDTO dto = full(extraDTO(20, 400));
        dto.setMejoras(List.of(mejora(21, 30, 350)));
        conDescuento(dto, " Conocido de la familia ", TipoDescuento.PORCENTAJE, 10.0);

        crear.crearCotizacion(dto);

        Cotizacion c = creada();
        // (23,800 + 400 + 350) = 24,550; 10 % = 2,455.
        assertThat(c.getDescuentoEspecialMonto()).isEqualTo(2455);
        assertThat(c.getTotal()).isEqualTo(22095);
        assertThat(c.getDescuentoEspecialMotivo()).isEqualTo("Conocido de la familia");
        assertThat(c.getDescuentoEspecialTipo()).isEqualTo(TipoDescuento.PORCENTAJE);
        assertThat(c.getDescuentoEspecialValor()).isEqualTo(10.0);
        // El precio pactado del paquete no cambia: el descuento especial va aparte.
        assertThat(c.getPrecioPaquete()).isEqualTo(23800);
    }

    @Test
    void elDescuentoEspecialSeSumaAlDescuentoPorFecha() {
        when(descuentoRepository.findByActivoTrue())
                .thenReturn(List.of(descuento(1, "Entre semana", TipoDescuento.PORCENTAJE, 10)));
        CotizacionDTO dto = conDescuento(full(), "Vecina", TipoDescuento.MONTO_FIJO, 500.0);

        crear.crearCotizacion(dto);

        Cotizacion c = creada();
        assertThat(c.getPrecioPaquete()).isEqualTo(21420);
        assertThat(c.getDescuentoMonto()).isEqualTo(2380);
        assertThat(c.getDescuentoEspecialMonto()).isEqualTo(500);
        assertThat(c.getTotal()).isEqualTo(20920);
    }

    @Test
    void elDescuentoEspecialSinMotivoSeRechaza() {
        CotizacionDTO dto = conDescuento(full(), "", TipoDescuento.MONTO_FIJO, 500.0);

        assertThatThrownBy(() -> crear.crearCotizacion(dto))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("motivo");
    }

    @Test
    void elDescuentoEspecialNoPuedePasarDelTotal() {
        CotizacionDTO dto = conDescuento(dto(1, null, null), "Cortesía", TipoDescuento.MONTO_FIJO, 10000.0);

        assertThatThrownBy(() -> crear.crearCotizacion(dto))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("mayor que el total");
    }

    @Test
    void alEditarSeRecalculaElPorcentajeYSePuedeQuitar() {
        Cotizacion c = existente(EstadoCotizacion.BORRADOR);
        modificar.modificarCotizacion(50L, conDescuento(full(), "Conocido", TipoDescuento.PORCENTAJE, 10.0));
        assertThat(c.getTotal()).isEqualTo(21420);

        // Con un extra más, el 10 % es sobre el nuevo subtotal.
        modificar.modificarCotizacion(50L, conDescuento(full(extraDTO(20, 400)), "Conocido", TipoDescuento.PORCENTAJE, 10.0));
        assertThat(c.getDescuentoEspecialMonto()).isEqualTo(2420);
        assertThat(c.getTotal()).isEqualTo(21780);

        modificar.modificarCotizacion(50L, full(extraDTO(20, 400)));
        assertThat(c.tieneDescuentoEspecial()).isFalse();
        assertThat(c.getDescuentoEspecialMotivo()).isNull();
        assertThat(c.getTotal()).isEqualTo(24200);
    }

    @Test
    void unaConfirmadaNoPuedeQuedarDebajoDeLoAbonado() {
        Cotizacion c = existente(EstadoCotizacion.VIGENTE);
        com.mycompany.persistencia.dominio.Pago pago = new com.mycompany.persistencia.dominio.Pago();
        pago.setCantidad(23000);
        when(pagoRepository.findByCotizacionId(50L)).thenReturn(List.of(pago));

        assertThatThrownBy(() -> modificar.modificarCotizacion(50L,
                conDescuento(full(), "Conocido", TipoDescuento.MONTO_FIJO, 1000.0)))
                .isInstanceOf(CotizacionException.class)
                .hasMessageContaining("no puede ser menor");
        assertThat(c.getTotal()).isEqualTo(23800);
    }

    @Test
    void laDiferenciaSugeridaEsLoQueCuestaDeMasElNuevoPorLasPiezas() {
        // Payasita incluida sin precio en el catálogo: se propone el precio completo de la nueva.
        assertThat(MejorasCotizacion.diferenciaSugerida(0, 850, 1)).isEqualTo(850.0);
        // 80 bollitos de $19 por rellenos de $21.
        assertThat(MejorasCotizacion.diferenciaSugerida(19, 21, 80)).isEqualTo(160.0);
        // Cantidad 0 cuenta como una pieza.
        assertThat(MejorasCotizacion.diferenciaSugerida(500, 650, 0)).isEqualTo(150.0);
        // Si el nuevo cuesta lo mismo o menos, no se propone cobrar nada.
        assertThat(MejorasCotizacion.diferenciaSugerida(1200, 850, 1)).isZero();
        assertThat(MejorasCotizacion.diferenciaSugerida(60, 60, 10)).isZero();
        // Centavos bien redondeados.
        assertThat(MejorasCotizacion.diferenciaSugerida(19.9, 21.25, 3)).isEqualTo(4.05);
    }
}
