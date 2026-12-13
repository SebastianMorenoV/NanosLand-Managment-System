package com.example.negocio.logistica.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycompany.common.dtos.ReporteLogisticaSemanalDTO;
import com.mycompany.common.dtos.ReporteLogisticaSemanalDTO.EntradaPedido;
import com.mycompany.common.dtos.ReporteLogisticaSemanalDTO.GrupoSemana;
import com.mycompany.persistencia.enums.GrupoPedido;
import com.mycompany.persistencia.enums.TurnoEvento;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** El pedido de la semana: por grupo, en el orden del cuaderno, y día por día. */
class PedidoDeLaSemanaTest {

    static final LocalDate LUNES = LocalDate.of(2026, 12, 14);
    List<ReporteLogisticaSemanalDTO.Dia> dias;

    @BeforeEach
    void setUp() {
        dias = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            ReporteLogisticaSemanalDTO.Dia dia = new ReporteLogisticaSemanalDTO.Dia();
            dia.setFecha(LUNES.plusDays(i));
            dias.add(dia);
        }
    }

    private ReporteLogisticaSemanalDTO.EventoLogistica evento(int dia, TurnoEvento turno, String festejado, String tematica) {
        ReporteLogisticaSemanalDTO.EventoLogistica e = new ReporteLogisticaSemanalDTO.EventoLogistica();
        e.setTurno(turno);
        e.setFestejado(festejado);
        e.setTematica(tematica);
        e.setCliente("Cliente de " + festejado);
        dias.get(dia).getEventos().add(e);
        return e;
    }

    private static void servicio(ReporteLogisticaSemanalDTO.EventoLogistica e, GrupoPedido grupo, String nombre,
                                 int cantidad, LocalTime hora, String especificaciones) {
        ReporteLogisticaSemanalDTO.Servicio s = new ReporteLogisticaSemanalDTO.Servicio();
        s.setGrupo(grupo);
        s.setNombre(nombre);
        s.setCantidad(cantidad);
        s.setHora(hora);
        s.setEspecificaciones(especificaciones);
        e.getServicios().add(s);
    }

    private static GrupoSemana grupo(List<GrupoSemana> pedido, GrupoPedido grupo) {
        return pedido.stream().filter(g -> g.getGrupo() == grupo).findFirst().orElseThrow();
    }

    @Test
    void losGruposVanEnElOrdenDelCuadernoYSoloLosQueTienenAlgo() {
        var sofia = evento(5, TurnoEvento.VESPERTINO, "Sofía", "Frozen");
        servicio(sofia, GrupoPedido.CENTROS_MESA, "Centro de mesa", 10, null, null);
        servicio(sofia, GrupoPedido.BOLLITOS, "Bollito", 80, LocalTime.of(16, 0), "Chocolate");
        servicio(sofia, GrupoPedido.COMIDA, "Barbacoa", 100, LocalTime.of(17, 0), null);
        servicio(sofia, GrupoPedido.NO_SE_PIDE, "1 hora extra", 1, null, null);

        List<GrupoSemana> pedido = GenerarReporteLogisticaSemanalUseCase.armarPedido(dias);

        assertThat(pedido).extracting(GrupoSemana::getGrupo)
                .containsExactly(GrupoPedido.COMIDA, GrupoPedido.BOLLITOS, GrupoPedido.CENTROS_MESA);
    }

    @Test
    void cadaGrupoLlevaLosSieteDiasYLoDelMismoDiaVaPorHora() {
        var sofia = evento(5, TurnoEvento.VESPERTINO, "Sofía", null);
        var mateo = evento(5, TurnoEvento.MATUTINO, "Mateo", null);
        servicio(sofia, GrupoPedido.BOLLITOS, "Bollito", 80, LocalTime.of(16, 0), "Chocolate");
        servicio(mateo, GrupoPedido.BOLLITOS, "Bollito relleno", 50, LocalTime.of(10, 30), null);
        servicio(mateo, GrupoPedido.BOLLITOS, "Bollito", 30, null, null);

        GrupoSemana bollitos = grupo(GenerarReporteLogisticaSemanalUseCase.armarPedido(dias), GrupoPedido.BOLLITOS);

        assertThat(bollitos.getDias()).hasSize(7);
        assertThat(bollitos.getDias().get(0).getEntradas()).isEmpty();
        assertThat(bollitos.getDias().get(5).getEntradas()).extracting(EntradaPedido::getHoraTexto, EntradaPedido::getTexto)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("10:30 am", "(50) Bollito relleno"),
                        org.assertj.core.groups.Tuple.tuple("4:00 pm", "(80) Bollito · Chocolate"),
                        org.assertj.core.groups.Tuple.tuple("sin hora", "(30) Bollito"));
        assertThat(bollitos.getTotalEntradas()).isEqualTo(3);
    }

    @Test
    void laDecoracionLlevaLaTematicaYElFestejado() {
        var sofia = evento(2, TurnoEvento.VESPERTINO, "Sofía", "Frozen");
        servicio(sofia, GrupoPedido.DECORACION, "Decoración de mesa principal", 1, LocalTime.of(13, 0), "Colores pastel");

        EntradaPedido entrada = grupo(GenerarReporteLogisticaSemanalUseCase.armarPedido(dias), GrupoPedido.DECORACION)
                .getDias().get(2).getEntradas().get(0);

        assertThat(entrada.getTexto()).isEqualTo("Decoración de mesa principal · Frozen · Sofía · Colores pastel");
        assertThat(entrada.getEvento()).contains("Sofía");
    }

    @Test
    void sinGrupoVaEnOtros() {
        var sofia = evento(0, TurnoEvento.MATUTINO, "Sofía", null);
        servicio(sofia, null, "Brincolín", 1, null, null);

        assertThat(GenerarReporteLogisticaSemanalUseCase.armarPedido(dias)).extracting(GrupoSemana::getGrupo)
                .containsExactly(GrupoPedido.OTROS);
    }

    @Test
    void textosDelPedido() {
        ReporteLogisticaSemanalDTO reporte = new ReporteLogisticaSemanalDTO();
        reporte.setInicio(LUNES);
        reporte.setFin(LUNES.plusDays(6));
        assertThat(reporte.getTitulo()).isEqualTo("Pedido de la semana del 14 al 20 de diciembre de 2026");

        ReporteLogisticaSemanalDTO.DiaPedido dia = new ReporteLogisticaSemanalDTO.DiaPedido();
        dia.setFecha(LUNES);
        assertThat(dia.getEtiqueta()).isEqualTo("Lun 14");
        dia.setFecha(LUNES.plusDays(2));
        assertThat(dia.getEtiqueta()).isEqualTo("Mié 16");
    }
}
