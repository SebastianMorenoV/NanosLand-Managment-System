package com.example.negocio.logistica.usecase;

import static com.example.negocio.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.negocio.cotizacion.usecase.DatosPaqueteCotizacion;
import com.example.negocio.cotizacion.usecase.PaqueteCotizado;
import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.DatosServicioPaqueteDTO;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.CotizacionMejora;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.dominio.LogisticaServicio;
import com.mycompany.persistencia.dominio.Paquete;
import com.mycompany.persistencia.dominio.Servicio;
import com.mycompany.persistencia.enums.CategoriaServicio;
import com.mycompany.persistencia.enums.EstadoEvento;
import com.mycompany.persistencia.enums.OrigenLogistica;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Hora de llegada y especificaciones de lo que incluye el paquete: de la cotización a la logística. */
class HorasDelPaqueteTest {

    GenerarLogisticaEventoUseCase logistica = new GenerarLogisticaEventoUseCase();

    Servicio barbacoa = comida(10, "Barbacoa");
    Servicio mesero = servicio(22, "Mesero(a)", 500, CategoriaServicio.EXTRA);
    Servicio payasita = servicio(21, "Payasita (2 horas)", 0, CategoriaServicio.INCLUIDO);
    Servicio payasita3 = servicio(30, "Payasita ARCOÍRIS (3 horas) con pintacaritas", 1500, CategoriaServicio.EXTRA);
    Servicio pinata = servicio(40, "Piñata", 400, CategoriaServicio.EXTRA);
    Paquete full = paqueteConTabla(2, "Paquete Full");
    Cotizacion cot;
    Evento evento;

    @BeforeEach
    void setUp() {
        incluido(full, payasita, 1);
        incluido(full, mesero, 2);
        cot = cotizacion(50, full, barbacoa, 100, 23800.0);
        PaqueteCotizado.guardarCopia(cot);
        evento = new Evento();
        evento.setEstado(EstadoEvento.CONFIRMADO);
        evento.setCotizacion(cot);
        evento.setLogisticaServicios(new ArrayList<>());
        cot.setEvento(evento);
    }

    private static DatosServicioPaqueteDTO datos(long servicioId, LocalTime hora, String especificaciones) {
        return new DatosServicioPaqueteDTO(servicioId, hora, especificaciones);
    }

    private LogisticaServicio registroDe(Servicio servicio) {
        return evento.getLogisticaServicios().stream()
                .filter(r -> r.getServicio().getId().equals(servicio.getId()))
                .findFirst().orElseThrow();
    }

    // ── Se guardan en la cotización ─────────────────────────────────────────

    @Test
    void seGuardanSoloLosDeServiciosDelPaqueteYLaComida() {
        DatosPaqueteCotizacion.guardar(cot, List.of(
                datos(21, LocalTime.of(16, 0), "  Con globos "),
                datos(10, LocalTime.of(15, 0), null),
                datos(40, LocalTime.of(17, 0), "No es del paquete"),
                datos(22, null, "   ")));

        assertThat(cot.getDatosPaquete()).extracting(d -> d.getServicioId()).containsExactly(21L, 10L);
        assertThat(DatosPaqueteCotizacion.de(cot, 21L))
                .isEqualTo(new DatosPaqueteCotizacion.Datos(LocalTime.of(16, 0), "Con globos"));
        assertThat(DatosPaqueteCotizacion.de(cot, 22L).vacio()).isTrue();
    }

    @Test
    void sinDatosEnLaModificacionSeConservanLosQueTenia() {
        DatosPaqueteCotizacion.guardar(cot, List.of(datos(21, LocalTime.of(16, 0), null)));

        DatosPaqueteCotizacion.guardar(cot, null);

        assertThat(DatosPaqueteCotizacion.de(cot, 21L).hora()).isEqualTo(LocalTime.of(16, 0));
    }

    @Test
    void alCambiarDePaqueteSeQuitanLosDeServiciosQueYaNoIncluye() {
        DatosPaqueteCotizacion.guardar(cot, List.of(datos(21, LocalTime.of(16, 0), null), datos(10, LocalTime.of(15, 0), null)));
        Paquete renta = paqueteFijo(1, "Renta de local", 9800);
        cot.setPaquete(renta);
        cot.setComida(null);
        PaqueteCotizado.guardarCopia(cot);

        DatosPaqueteCotizacion.guardar(cot, null);

        assertThat(cot.getDatosPaquete()).isEmpty();
    }

    @Test
    void lasEspecificacionesTienenLimite() {
        assertThatThrownBy(() -> DatosPaqueteCotizacion.guardar(cot, List.of(datos(21, null, "x".repeat(501)))))
                .isInstanceOf(CotizacionException.class);
    }

    // ── Pasan a la logística ────────────────────────────────────────────────

    @Test
    void alConfirmarLoDelPaqueteLlevaSuHoraYEspecificaciones() {
        DatosPaqueteCotizacion.guardar(cot, List.of(
                datos(22, LocalTime.of(15, 30), "Con corbata"),
                datos(10, LocalTime.of(17, 0), "Sin picante")));

        logistica.sincronizar(evento, false);

        assertThat(registroDe(mesero).getHoraRequerida()).isEqualTo(LocalTime.of(15, 30));
        assertThat(registroDe(mesero).getEspecificaciones()).isEqualTo("Cantidad: 2. Con corbata");
        assertThat(registroDe(barbacoa).getHoraRequerida()).isEqualTo(LocalTime.of(17, 0));
        assertThat(registroDe(barbacoa).getEspecificaciones()).isEqualTo("Cantidad: 100. Sin picante");
        assertThat(registroDe(payasita).getHoraRequerida()).isNull();
    }

    @Test
    void cambiarLaHoraEnLaCotizacionLaCambiaEnLaLogisticaYConservaLoDemas() {
        DatosPaqueteCotizacion.guardar(cot, List.of(datos(21, LocalTime.of(16, 0), "Con globos")));
        logistica.sincronizar(evento, false);
        registroDe(payasita).setResponsableTurno("Ana");

        DatosPaqueteCotizacion.guardar(cot, List.of(datos(21, LocalTime.of(17, 0), "Con globos")));
        logistica.sincronizar(evento, false);

        assertThat(registroDe(payasita).getHoraRequerida()).isEqualTo(LocalTime.of(17, 0));
        assertThat(registroDe(payasita).getEspecificaciones()).isEqualTo("Con globos");
        assertThat(registroDe(payasita).getResponsableTurno()).isEqualTo("Ana");
    }

    @Test
    void loEscritoEnLaLogisticaSeConservaMientrasNoCambieEnLaCotizacion() {
        DatosPaqueteCotizacion.guardar(cot, List.of(datos(21, LocalTime.of(16, 0), "Con globos")));
        logistica.sincronizar(evento, false);
        registroDe(payasita).setEspecificaciones("Con globos y burbujas");

        cot.setPersonas(80);
        logistica.sincronizar(evento, false);

        assertThat(registroDe(payasita).getEspecificaciones()).isEqualTo("Con globos y burbujas");
        assertThat(registroDe(payasita).getHoraRequerida()).isEqualTo(LocalTime.of(16, 0));
    }

    @Test
    void quitarLaHoraEnLaCotizacionLaQuitaDeLaLogistica() {
        DatosPaqueteCotizacion.guardar(cot, List.of(datos(22, LocalTime.of(15, 30), "Con corbata")));
        logistica.sincronizar(evento, false);

        DatosPaqueteCotizacion.guardar(cot, List.of());
        logistica.sincronizar(evento, false);

        assertThat(registroDe(mesero).getHoraRequerida()).isNull();
        assertThat(registroDe(mesero).getEspecificaciones()).isEqualTo("Cantidad: 2");
        assertThat(registroDe(mesero).getClaveExtra()).isNull();
    }

    @Test
    void losRegistrosDeAntesSinDatosEnLaCotizacionNoCambian() {
        logistica.sincronizar(evento, false);
        registroDe(mesero).setHoraRequerida(LocalTime.of(14, 0));

        logistica.sincronizar(evento, false);

        assertThat(registroDe(mesero).getHoraRequerida()).isEqualTo(LocalTime.of(14, 0));
    }

    @Test
    void laMejoraTomaLaHoraDelServicioQueReemplaza() {
        CotizacionMejora mejora = new CotizacionMejora();
        mejora.setCotizacion(cot);
        mejora.setServicioOriginal(payasita);
        mejora.setNombreOriginal(payasita.getNombre());
        mejora.setServicioMejora(payasita3);
        mejora.setNombreMejora(payasita3.getNombre());
        cot.getMejoras().add(mejora);
        DatosPaqueteCotizacion.guardar(cot, List.of(datos(21, LocalTime.of(16, 0), "Temática Frozen")));

        logistica.sincronizar(evento, false);

        LogisticaServicio registro = registroDe(payasita3);
        assertThat(registro.getOrigen()).isEqualTo(OrigenLogistica.PAQUETE);
        assertThat(registro.getHoraRequerida()).isEqualTo(LocalTime.of(16, 0));
        assertThat(registro.getEspecificaciones()).isEqualTo("Temática Frozen");
    }

    @Test
    void lasPartesDelPaqueteLlevanSusDatosParaElPedido() {
        DatosPaqueteCotizacion.guardar(cot, List.of(datos(10, LocalTime.of(17, 0), "Sin picante")));

        GenerarLogisticaEventoUseCase.Parte comida = logistica.partesContratadas(cot).stream()
                .filter(p -> p.servicio() == barbacoa).findFirst().orElseThrow();

        assertThat(comida.hora()).isEqualTo(LocalTime.of(17, 0));
        assertThat(comida.especificaciones()).isEqualTo("Sin picante");
    }
}
