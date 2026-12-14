/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.example.negocio.cotizacion.usecase;

import com.example.negocio.evento.usecase.HorarioEvento;
import com.example.negocio.exception.CotizacionException;
import com.example.negocio.logistica.usecase.GenerarLogisticaEventoUseCase;
import com.example.negocio.precio.CalcularPrecioPaqueteUseCase;
import com.example.negocio.precio.DescuentoEspecial;
import com.example.negocio.precio.Dinero;
import com.example.negocio.precio.PrecioPaquete;
import com.mycompany.common.dtos.CotizacionDTO;
import com.mycompany.common.dtos.MejoraServicioDTO;
import com.mycompany.common.mapper.CotizacionMapper;
import com.mycompany.persistencia.dominio.Cliente;
import com.mycompany.persistencia.dominio.Cotizacion;
import com.mycompany.persistencia.dominio.CotizacionMejora;
import com.mycompany.persistencia.dominio.DetalleCotizacion;
import com.mycompany.persistencia.dominio.Paquete;
import com.mycompany.persistencia.dominio.Servicio;
import com.mycompany.persistencia.enums.EstadoCotizacion;
import com.mycompany.persistencia.enums.EstadoEvento;
import com.mycompany.persistencia.enums.TurnoEvento;
import com.mycompany.persistencia.repository.ClienteRepository;
import com.mycompany.persistencia.repository.CotizacionRepository;
import com.mycompany.persistencia.repository.EventoRepository;
import com.mycompany.persistencia.repository.PaqueteRepository;
import com.mycompany.persistencia.repository.PagoRepository;
import com.mycompany.persistencia.repository.ServicioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 *
 * @author skyro
 */
@Service
@RequiredArgsConstructor
public class ModificarCotizacionUseCase {

    private final CotizacionRepository cotizacionRepository;
    private final ClienteRepository clienteRepository;
    private final PaqueteRepository paqueteRepository;
    private final ServicioRepository servicioRepository;
    private final EventoRepository eventoRepository;
    private final PagoRepository pagoRepository;
    private final GenerarLogisticaEventoUseCase generarLogisticaEventoUseCase;
    private final CalcularPrecioPaqueteUseCase calcularPrecioPaqueteUseCase;

    @Transactional
    public CotizacionDTO modificarCotizacion(Long cotizacionId, CotizacionDTO dto) {
        if (cotizacionId == null) {
            throw new CotizacionException("Debe indicar la cotización a modificar.");
        }
        if (dto == null) {
            throw new CotizacionException("El objeto de cotización no puede ser nulo.");
        }

        Cotizacion existente = cotizacionRepository.findById(cotizacionId)
            .orElseThrow(() -> new CotizacionException("No existe la cotización indicada."));

        if (existente.getEstado() == EstadoCotizacion.CANCELADA
                || existente.getEstado() == EstadoCotizacion.ELIMINADA) {
            throw new CotizacionException("La cotización está cancelada y ya no se puede modificar.");
        }

        // ── Validaciones de campos obligatorios ─────────────────────────────
        if (dto.getClienteId() == null) {
            throw new CotizacionException("Debe seleccionar un cliente para la cotización.");
        }
        if (dto.getFecha() == null) {
            throw new CotizacionException("Debe seleccionar una fecha para el evento.");
        }
        if (dto.getTurno() == null) {
            throw new CotizacionException("Debe seleccionar un turno (Matutino o Vespertino).");
        }
        HorarioEvento.validar(dto.getHoraInicio(), dto.getHoraFin());
        if (dto.getPaqueteId() == null) {
            throw new CotizacionException("Debe seleccionar un paquete base para la cotización.");
        }

        // Mismos límites que al crear, para evitar "Data too long" (VARCHAR 255)
        if (dto.getNombreFestejado() != null && dto.getNombreFestejado().length() > 255) {
            throw new CotizacionException("El nombre del festejado es demasiado largo (máximo 255 caracteres).");
        }
        if (dto.getEdadFestejado() != null
                && (dto.getEdadFestejado() < 0 || dto.getEdadFestejado() > com.mycompany.common.util.Festejado.EDAD_MAXIMA)) {
            throw new CotizacionException("La edad del festejado debe ser de 0 a "
                + com.mycompany.common.util.Festejado.EDAD_MAXIMA + " años.");
        }
        if (dto.getTematica() != null && dto.getTematica().length() > 255) {
            throw new CotizacionException("La temática es demasiado larga (máximo 255 caracteres).");
        }
        if (dto.getNotas() != null && dto.getNotas().length() > 255) {
            throw new CotizacionException("Las notas del evento son demasiado largas (máximo 255 caracteres).");
        }

        if (dto.getFecha().isBefore(LocalDate.now())) {
            throw new CotizacionException("La fecha del evento no puede ser en el pasado. Seleccione una fecha válida.");
        }

        Cliente cliente = clienteRepository.findById(dto.getClienteId())
            .orElseThrow(() -> new CotizacionException(
                "El cliente con ID " + dto.getClienteId() + " no existe en el sistema."
            ));

        Paquete paquete = paqueteRepository.findById(dto.getPaqueteId())
            .orElseThrow(() -> new CotizacionException(
                "El paquete con ID " + dto.getPaqueteId() + " no existe en el catálogo."
            ));

        // Precio del paquete: el pactado si no cambió el paquete, la comida, las personas ni la
        // fecha; si cambiaron, se vuelve a cotizar (con el descuento de la fecha). Se calcula
        // antes de modificar la cotización porque compara contra lo guardado.
        // Con otro paquete, comida o personas se vuelve a cotizar con el catálogo de hoy: precio y
        // lo que incluye el paquete. Si no, se respeta lo pactado.
        boolean otraSeleccion = !CalcularPrecioPaqueteUseCase.mismoPaquete(
            existente, paquete.getId(), dto.getComidaId(), dto.getPersonas());
        PrecioPaquete precio = calcularPrecioPaqueteUseCase.precioParaCotizacion(
            existente, paquete, dto.getComidaId(), dto.getPersonas(), dto.getFecha());
        double precioPaquete = precio.precio();
        Servicio comida = dto.getComidaId() == null ? null : servicioRepository.findById(dto.getComidaId())
            .orElseThrow(() -> new CotizacionException("La comida seleccionada no existe en el catálogo."));
        // Extras que ya tenía: se aceptan aunque hoy ya no sean de categoría Extra.
        Set<Long> extrasYaContratados = existente.getServiciosExtra() == null ? Set.of()
            : existente.getServiciosExtra().stream()
                .filter(d -> d.getServicio() != null)
                .map(d -> d.getServicio().getId())
                .collect(Collectors.toSet());
        // Igual con los servicios que ya entregaba como mejora del paquete.
        Set<Long> mejorasYaContratadas = existente.getMejoras() == null ? Set.of()
            : existente.getMejoras().stream()
                .filter(m -> m != null && m.getServicioMejora() != null)
                .map(m -> m.getServicioMejora().getId())
                .collect(Collectors.toSet());
        // Sin mejoras en el DTO (null) se conservan las que tenía; se vuelven a revisar contra el paquete.
        List<MejoraServicioDTO> mejorasCapturadas = dto.getMejoras() != null ? dto.getMejoras()
            : MejorasCotizacion.comoSeCapturaron(existente.getMejoras());

        // ── Validación: no duplicar turno (excluyendo la cotización actual) ─
        LocalDate fechaNueva = dto.getFecha();
        TurnoEvento turnoNuevo = dto.getTurno();
        
        var eventoExistente = existente.getEvento();
        if (eventoExistente == null) {
            throw new CotizacionException("La cotización no tiene un evento asociado válido.");
        }

        boolean cambioFechaTurno = eventoExistente.getFecha() == null
            || eventoExistente.getTurno() == null
            || !eventoExistente.getFecha().equals(fechaNueva)
            || !eventoExistente.getTurno().equals(turnoNuevo);

        if (cambioFechaTurno && (eventoExistente.getEstado() == EstadoEvento.EN_CURSO
                || eventoExistente.getEstado() == EstadoEvento.FINALIZADO)) {
            throw new CotizacionException(eventoExistente.getEstado() == EstadoEvento.EN_CURSO
                ? com.example.negocio.evento.usecase.ReprogramarEventoUseCase.MENSAJE_EN_CURSO
                : "El evento ya se realizó y no se puede cambiar de fecha ni de turno.");
        }

        if (cambioFechaTurno) {
            // Solo bloqueamos si la nueva fecha/turno ya tiene OTRO evento confirmado
            // (los borradores de otros clientes no apartan el turno).
            boolean turnoOcupado = eventoRepository.existsByFechaAndTurnoAndEstadoInAndIdNot(
                fechaNueva, turnoNuevo,
                com.example.negocio.agenda.usecase.VerificarDisponibilidadTurnoUseCase.ESTADOS_QUE_OCUPAN,
                eventoExistente.getId());

            if (turnoOcupado) {
                throw new CotizacionException("Ya existe un evento confirmado para esta fecha y turno. Seleccione otro turno.");
            }
        }
        // ── Actualización de campos base ───────────────────────────────────
        existente.setCliente(cliente);
        existente.setPaquete(paquete);
        existente.setComida(comida);
        existente.setPersonas(dto.getPersonas());
        precio.guardarEn(existente);
        if (otraSeleccion || !existente.tieneCopiaDelPaquete()) {
            PaqueteCotizado.guardarCopia(existente);
        }

        eventoExistente.setFecha(dto.getFecha());
        eventoExistente.setTurno(dto.getTurno());
        eventoExistente.setHoraInicio(dto.getHoraInicio());
        eventoExistente.setHoraFin(dto.getHoraFin());
        eventoExistente.setNombreFestejado(dto.getNombreFestejado());
        eventoExistente.setEdadFestejado(dto.getEdadFestejado());
        eventoExistente.setTematica(dto.getTematica());
        
        existente.setNotas(dto.getNotas());

        // El estado NO se toma del DTO: solo cambia al registrar pagos (VIGENTE)
        // o al cancelar/eliminar. Así una cotización ya pagada no puede volver
        // a BORRADOR porque la pantalla tenga un estado desactualizado.

        // ── Persistencia de servicios extra y mejoras + recálculo total ──
        List<DetalleCotizacion> detallesEntidad = LineasExtraCotizacion.construir(
            dto.getDetalles(), existente, servicioRepository, extrasYaContratados);
        // Las mejoras se revisan contra la copia del paquete, ya renovada arriba si cambió la selección.
        List<CotizacionMejora> mejoras = MejorasCotizacion.construir(
            mejorasCapturadas, existente, servicioRepository, mejorasYaContratadas);
        TotalCotizacion desglose = TotalCotizacion.de(precioPaquete, LineasExtraCotizacion.total(detallesEntidad),
            MejorasCotizacion.total(mejoras), dto.getDescuentoEspecialTipo(), dto.getDescuentoEspecialValor());
        DescuentoEspecial.validar(dto.getDescuentoEspecialMotivo(), dto.getDescuentoEspecialTipo(),
            dto.getDescuentoEspecialValor(), desglose.subtotal());
        double total = desglose.total();

        // Limpiar y agregar a la colección existente en lugar de reemplazarla (Evita el error de orphan deletion)
        if (existente.getServiciosExtra() != null) {
            existente.getServiciosExtra().clear();
            existente.getServiciosExtra().addAll(detallesEntidad);
        } else {
            existente.setServiciosExtra(detallesEntidad);
        }
        if (existente.getMejoras() != null) {
            existente.getMejoras().clear();
            existente.getMejoras().addAll(mejoras);
        } else {
            existente.setMejoras(mejoras);
        }
        // Hora y especificaciones de lo que incluye el paquete; sin ellas en el DTO se conservan.
        DatosPaqueteCotizacion.guardar(existente, dto.getDatosPaquete());
        DescuentoEspecial.guardarEn(existente, dto.getDescuentoEspecialMotivo(), dto.getDescuentoEspecialTipo(),
            dto.getDescuentoEspecialValor(), desglose.descuentoEspecial());
        
        // El total nunca puede quedar por debajo de lo que el cliente ya pagó.
        List<com.mycompany.persistencia.dominio.Pago> pagosExistentes = pagoRepository.findByCotizacionId(cotizacionId);
        double anticipoExistente = pagosExistentes == null ? 0.0 : pagosExistentes.stream().mapToDouble(com.mycompany.persistencia.dominio.Pago::getCantidad).sum();
        if (existente.getEstado() == EstadoCotizacion.VIGENTE) {
            // Confirmada: tampoco puede bajar del anticipo mínimo.
            double minimoRequerido = Math.max(RegistrarAnticipoUseCase.anticipoMinimo(total), anticipoExistente);
            if (total < minimoRequerido) {
                throw new CotizacionException(String.format("El nuevo total de la cotización ($%,.2f) no puede ser menor al monto ya abonado o requerido ($%,.2f).", total, minimoRequerido));
            }
        } else if (anticipoExistente > 0 && Dinero.aCentavos(total) <= Dinero.aCentavos(anticipoExistente)) {
            // Borrador con abonos: si el total queda igual o por debajo de lo abonado ya no
            // hay saldo, no se admite otro abono y la cotización no se podría confirmar.
            throw new CotizacionException(String.format("El nuevo total de la cotización ($%,.2f) debe ser mayor a lo que "
                + "el cliente ya abonó ($%,.2f): si no, ya no se le podría cobrar el anticipo para confirmarla.",
                total, anticipoExistente));
        }
        
        existente.setTotal(total);

        // Si el evento ya está confirmado, su logística sigue a los servicios contratados:
        // se agregan los nuevos y se quitan los que salieron de la cotización.
        generarLogisticaEventoUseCase.sincronizar(eventoExistente, false);

        Cotizacion guardada = cotizacionRepository.save(existente);
        return CotizacionMapper.toDTO(guardada);
    }
}
