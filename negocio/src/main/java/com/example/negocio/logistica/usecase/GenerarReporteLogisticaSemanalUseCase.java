package com.example.negocio.logistica.usecase;

import com.example.negocio.evento.usecase.ActualizarEstadosPorFechaUseCase;
import com.example.negocio.exception.CotizacionException;
import com.mycompany.common.dtos.ReporteLogisticaSemanalDTO;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.Evento;
import com.mycompany.persistencia.dominio.LogisticaServicio;
import com.mycompany.persistencia.enums.EstadoEvento;
import com.mycompany.persistencia.enums.GrupoPedido;
import com.mycompany.persistencia.repository.EventoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Genera el «Pedido de la semana»: para la semana (lunes a domingo) de una fecha dada, lo que hay que
 * pedir por grupo (comida, bollitos, payasitas...), día por día, como en el cuaderno de la encargada.
 * Se arma con la logística de cada evento (lo del paquete y los extras, con su hora y lo que se pidió).
 *
 * Incluye los eventos confirmados, en curso y finalizados. Los finalizados entran
 * para que el reporte de la semana en curso no pierda los días que ya pasaron; los
 * borradores sin anticipo y los cancelados no aparecen.
 */
@Service
@RequiredArgsConstructor
public class GenerarReporteLogisticaSemanalUseCase {

    private static final List<EstadoEvento> ESTADOS_INCLUIDOS =
        List.of(EstadoEvento.CONFIRMADO, EstadoEvento.EN_CURSO, EstadoEvento.FINALIZADO);

    private final EventoRepository eventoRepository;
    private final GenerarLogisticaEventoUseCase generarLogisticaEventoUseCase;
    private final ActualizarEstadosPorFechaUseCase actualizarEstadosPorFechaUseCase;

    /**
     * @param fechaDeLaSemana cualquier día de la semana que se quiere consultar.
     */
    @Transactional
    public ReporteLogisticaSemanalDTO generar(LocalDate fechaDeLaSemana) {
        if (fechaDeLaSemana == null) {
            throw new CotizacionException("Debe indicar la semana del reporte.");
        }
        // Pone al día los estados (en curso / finalizado) según la fecha de hoy.
        actualizarEstadosPorFechaUseCase.actualizar();

        LocalDate lunes = fechaDeLaSemana.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate domingo = lunes.plusDays(6);

        ReporteLogisticaSemanalDTO reporte = new ReporteLogisticaSemanalDTO();
        reporte.setInicio(lunes);
        reporte.setFin(domingo);

        Map<LocalDate, ReporteLogisticaSemanalDTO.Dia> dias = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) {
            ReporteLogisticaSemanalDTO.Dia dia = new ReporteLogisticaSemanalDTO.Dia();
            dia.setFecha(lunes.plusDays(i));
            dias.put(dia.getFecha(), dia);
        }

        List<Evento> eventos = new ArrayList<>(eventoRepository.findByFechaBetweenWithRelations(lunes, domingo));
        eventos.removeIf(e -> !ESTADOS_INCLUIDOS.contains(e.getEstado()) || e.getCotizacion() == null);
        // Dentro de cada día: primero el turno matutino, y por hora de inicio.
        eventos.sort(Comparator
            .comparing((Evento e) -> e.getTurno() == null ? Integer.MAX_VALUE : e.getTurno().ordinal())
            .thenComparing(e -> e.getHoraInicio() == null ? LocalTime.MAX : e.getHoraInicio())
            .thenComparing(Evento::getId));

        int totalServicios = 0;
        for (Evento evento : eventos) {
            ReporteLogisticaSemanalDTO.Dia dia = dias.get(evento.getFecha());
            if (dia == null) {
                continue;
            }
            ReporteLogisticaSemanalDTO.EventoLogistica dto = aDTO(evento);
            dia.getEventos().add(dto);
            for (ReporteLogisticaSemanalDTO.Servicio s : dto.getServicios()) {
                totalServicios += s.getCantidad();
            }
        }

        for (ReporteLogisticaSemanalDTO.Dia dia : dias.values()) {
            dia.setResumen(consolidar(dia.getEventos()));
            reporte.getDias().add(dia);
        }
        reporte.setGrupos(armarPedido(reporte.getDias()));
        reporte.setTotalEventos(eventos.size());
        reporte.setTotalServicios(totalServicios);
        return reporte;
    }

    private ReporteLogisticaSemanalDTO.EventoLogistica aDTO(Evento evento) {
        Cotizacion cotizacion = evento.getCotizacion();
        ReporteLogisticaSemanalDTO.EventoLogistica dto = new ReporteLogisticaSemanalDTO.EventoLogistica();
        dto.setEventoId(evento.getId());
        dto.setFolio(cotizacion.getFolio());
        if (cotizacion.getCliente() != null) {
            dto.setCliente(cotizacion.getCliente().getNombre());
            dto.setTelefono(cotizacion.getCliente().getTelefono());
        }
        // Con la edad: a decoración le sirve (velas, números).
        dto.setFestejado(com.mycompany.common.util.Festejado.texto(evento.getNombreFestejado(), evento.getEdadFestejado()));
        dto.setTematica(evento.getTematica());
        dto.setPaquete(cotizacion.getPaquete() == null ? null : com.mycompany.common.util.DescripcionPaquete.de(
            cotizacion.getPaquete().getNombre(),
            cotizacion.getComida() != null ? cotizacion.getComida().getNombre() : null,
            cotizacion.getPersonas()));
        dto.setNotas(evento.getNotas() != null && !evento.getNotas().isBlank()
            ? evento.getNotas() : cotizacion.getNotas());
        dto.setTurno(evento.getTurno());
        dto.setHoraInicio(evento.getHoraInicio());
        dto.setHoraFin(evento.getHoraFin());
        dto.setEstado(evento.getEstado());

        // Cantidad contratada de cada servicio (paquete + extras).
        Map<Long, GenerarLogisticaEventoUseCase.Contratado> contratados =
            generarLogisticaEventoUseCase.serviciosContratados(cotizacion);

        // Un evento confirmado antes de que existiera la bitácora automática la recibe aquí.
        generarLogisticaEventoUseCase.sincronizar(evento, true);
        List<LogisticaServicio> bitacora = evento.getLogisticaServicios();

        List<ReporteLogisticaSemanalDTO.Servicio> servicios = new ArrayList<>();
        if (bitacora != null && !bitacora.isEmpty()) {
            for (LogisticaServicio registro : bitacora) {
                ReporteLogisticaSemanalDTO.Servicio s = new ReporteLogisticaSemanalDTO.Servicio();
                Long idServicio = registro.getServicio() != null ? registro.getServicio().getId() : null;
                s.setNombre(registro.getServicio() != null ? registro.getServicio().getNombre() : "Servicio");
                s.setGrupo(registro.getServicio() != null ? registro.getServicio().grupoDelPedido() : GrupoPedido.OTROS);
                // Cada registro lleva su cantidad (lo del paquete y cada extra van aparte). Los de
                // antes de separarlos no la tienen: eran el total del servicio.
                GenerarLogisticaEventoUseCase.Contratado c = idServicio != null ? contratados.get(idServicio) : null;
                s.setCantidad(registro.getCantidad() != null ? Math.max(1, registro.getCantidad())
                    : c != null ? Math.max(1, c.cantidad) : 1);
                s.setExtra(registro.getOrigen() == com.mycompany.persistencia.enums.OrigenLogistica.EXTRA);
                s.setHora(registro.getHoraRequerida());
                s.setUbicacion(registro.getUbicacionMontaje());
                s.setEspecificaciones(sinCantidad(registro.getEspecificaciones()));
                s.setDesglose(registro.getDesgloseOpciones());
                s.setResponsable(registro.getResponsableTurno());
                s.setEstado(registro.getEstado());
                servicios.add(s);
            }
        } else {
            // Sin bitácora (evento finalizado con datos antiguos): se listan los servicios
            // contratados en la cotización, sin estado ni responsable.
            for (GenerarLogisticaEventoUseCase.Parte parte : generarLogisticaEventoUseCase.partesContratadas(cotizacion)) {
                ReporteLogisticaSemanalDTO.Servicio s = new ReporteLogisticaSemanalDTO.Servicio();
                s.setNombre(parte.servicio().getNombre());
                s.setGrupo(parte.servicio().grupoDelPedido());
                s.setCantidad(Math.max(1, parte.cantidad()));
                s.setExtra(parte.origen() == com.mycompany.persistencia.enums.OrigenLogistica.EXTRA);
                s.setHora(parte.hora());
                s.setEspecificaciones(parte.especificaciones());
                if (parte.detalle() != null) {
                    s.setUbicacion(parte.detalle().getUbicacionMontaje());
                    s.setDesglose(parte.detalle().getDesgloseOpciones());
                }
                servicios.add(s);
            }
        }
        // Primero lo que tiene hora (en orden), luego el resto por nombre.
        servicios.sort(Comparator
            .comparing((ReporteLogisticaSemanalDTO.Servicio s) -> s.getHora() == null ? LocalTime.MAX : s.getHora())
            .thenComparing(s -> s.getNombre() == null ? "" : s.getNombre(), String.CASE_INSENSITIVE_ORDER));
        dto.setServicios(servicios);
        return dto;
    }

    /**
     * Reparte lo de todos los eventos en los grupos del pedido, en el orden del cuaderno; dentro de
     * cada grupo, día por día y por hora. Lo que no se le pide a nadie no aparece, ni los grupos vacíos.
     */
    static List<ReporteLogisticaSemanalDTO.GrupoSemana> armarPedido(List<ReporteLogisticaSemanalDTO.Dia> dias) {
        Map<GrupoPedido, ReporteLogisticaSemanalDTO.GrupoSemana> porGrupo = new EnumMap<>(GrupoPedido.class);
        for (int i = 0; i < dias.size(); i++) {
            ReporteLogisticaSemanalDTO.Dia dia = dias.get(i);
            for (ReporteLogisticaSemanalDTO.EventoLogistica evento : dia.getEventos()) {
                for (ReporteLogisticaSemanalDTO.Servicio s : evento.getServicios()) {
                    GrupoPedido grupo = s.getGrupo() != null ? s.getGrupo() : GrupoPedido.OTROS;
                    if (grupo == GrupoPedido.NO_SE_PIDE) continue;
                    ReporteLogisticaSemanalDTO.GrupoSemana semana = porGrupo.computeIfAbsent(grupo, g -> grupoVacio(g, dias));
                    semana.getDias().get(i).getEntradas().add(entrada(s, evento, grupo));
                }
            }
        }
        Comparator<ReporteLogisticaSemanalDTO.EntradaPedido> porHora = Comparator
            .comparing((ReporteLogisticaSemanalDTO.EntradaPedido e) -> e.getHora() == null ? LocalTime.MAX : e.getHora())
            .thenComparing(e -> e.getTurno() == null ? Integer.MAX_VALUE : e.getTurno().ordinal())
            .thenComparing(e -> e.getNombre() == null ? "" : e.getNombre(), String.CASE_INSENSITIVE_ORDER);
        for (ReporteLogisticaSemanalDTO.GrupoSemana semana : porGrupo.values()) {
            for (ReporteLogisticaSemanalDTO.DiaPedido dia : semana.getDias()) {
                dia.getEntradas().sort(porHora);
            }
        }
        // EnumMap recorre los grupos en el orden en que están declarados: el del cuaderno.
        return new ArrayList<>(porGrupo.values());
    }

    private static ReporteLogisticaSemanalDTO.GrupoSemana grupoVacio(GrupoPedido grupo,
                                                                    List<ReporteLogisticaSemanalDTO.Dia> dias) {
        ReporteLogisticaSemanalDTO.GrupoSemana semana = new ReporteLogisticaSemanalDTO.GrupoSemana();
        semana.setGrupo(grupo);
        for (ReporteLogisticaSemanalDTO.Dia dia : dias) {
            ReporteLogisticaSemanalDTO.DiaPedido diaPedido = new ReporteLogisticaSemanalDTO.DiaPedido();
            diaPedido.setFecha(dia.getFecha());
            semana.getDias().add(diaPedido);
        }
        return semana;
    }

    private static ReporteLogisticaSemanalDTO.EntradaPedido entrada(ReporteLogisticaSemanalDTO.Servicio s,
                                                                   ReporteLogisticaSemanalDTO.EventoLogistica evento,
                                                                   GrupoPedido grupo) {
        ReporteLogisticaSemanalDTO.EntradaPedido entrada = new ReporteLogisticaSemanalDTO.EntradaPedido();
        entrada.setHora(s.getHora());
        entrada.setTurno(evento.getTurno());
        entrada.setCantidad(s.getCantidad());
        entrada.setNombre(s.getNombre());
        entrada.setExtra(s.isExtra());
        entrada.setEvento(evento.getDescripcion());
        List<String> detalle = new ArrayList<>();
        // La decoración se pide con la temática y el nombre del festejado.
        if (grupo == GrupoPedido.DECORACION) {
            agregar(detalle, evento.getTematica());
            agregar(detalle, evento.getFestejado());
        }
        agregar(detalle, s.getEspecificaciones());
        agregar(detalle, s.getDesglose());
        entrada.setDetalle(detalle.isEmpty() ? null : String.join(" · ", detalle));
        return entrada;
    }

    private static void agregar(List<String> partes, String valor) {
        if (valor != null && !valor.isBlank()) {
            partes.add(valor.trim());
        }
    }

    /** La bitácora guarda "Cantidad: N" al inicio de las especificaciones; aquí va en su propia columna. */
    private static String sinCantidad(String especificaciones) {
        if (especificaciones == null) {
            return null;
        }
        String texto = especificaciones.replaceFirst("^Cantidad: \\d+\\.?\\s*", "").trim();
        return texto.isEmpty() ? null : texto;
    }

    /** Suma por servicio las cantidades de todos los eventos del día. */
    private static List<ReporteLogisticaSemanalDTO.Resumen> consolidar(
            List<ReporteLogisticaSemanalDTO.EventoLogistica> eventos) {
        Map<String, ReporteLogisticaSemanalDTO.Resumen> porServicio = new LinkedHashMap<>();
        for (ReporteLogisticaSemanalDTO.EventoLogistica evento : eventos) {
            for (ReporteLogisticaSemanalDTO.Servicio s : evento.getServicios()) {
                ReporteLogisticaSemanalDTO.Resumen r = porServicio.computeIfAbsent(s.getNombre(), nombre -> {
                    ReporteLogisticaSemanalDTO.Resumen nuevo = new ReporteLogisticaSemanalDTO.Resumen();
                    nuevo.setNombre(nombre);
                    return nuevo;
                });
                r.setCantidad(r.getCantidad() + s.getCantidad());
                r.setEventos(r.getEventos() + 1);
            }
        }
        List<ReporteLogisticaSemanalDTO.Resumen> resumen = new ArrayList<>(porServicio.values());
        resumen.sort(Comparator.comparing(ReporteLogisticaSemanalDTO.Resumen::getNombre, String.CASE_INSENSITIVE_ORDER));
        return resumen;
    }
}
