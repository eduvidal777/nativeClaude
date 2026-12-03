package com.mesatech.solicitudes.service;

import com.mesatech.solicitudes.dto.SolicitudEstadoCambiadoEvent;
import com.mesatech.solicitudes.model.EstadoSeguimiento;
import com.mesatech.solicitudes.model.HistorialEstadoSolicitud;
import com.mesatech.solicitudes.repository.HistorialEstadoSolicitudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class HistorialEstadoService {

    private final HistorialEstadoSolicitudRepository repository;

    public HistorialEstadoService(HistorialEstadoSolicitudRepository repository) {
        this.repository = repository;
    }

    /**
     * Regla de negocio EP3 (Tópico 2 - Cambio de estado):
     * - Cuando pasa a RESUELTA o CERRADA -> SALIO_DE_ATENCION (salioDeAtencion = true)
     * - Para los demás cambios válidos -> EN_SEGUIMIENTO (salioDeAtencion = false)
     */
    public EstadoSeguimiento evaluarEstadoSeguimiento(String estadoNuevo) {
        if (estadoNuevo != null) {
            String upper = estadoNuevo.trim().toUpperCase(Locale.ROOT);
            if ("RESUELTA".equals(upper) || "CERRADA".equals(upper)) {
                return EstadoSeguimiento.SALIO_DE_ATENCION;
            }
        }
        return EstadoSeguimiento.EN_SEGUIMIENTO;
    }

    @Transactional
    public HistorialEstadoSolicitud procesarCambioEstado(
            SolicitudEstadoCambiadoEvent event,
            String topic,
            int partition,
            long offset,
            String key
    ) {
        EstadoSeguimiento estadoSeguimiento = evaluarEstadoSeguimiento(event.getEstadoNuevo());

        HistorialEstadoSolicitud historial = HistorialEstadoSolicitud.builder()
                .eventId(event.getEventId())
                .solicitudId(event.getSolicitudId())
                .estadoAnterior(event.getEstadoAnterior())
                .estadoNuevo(event.getEstadoNuevo())
                .estadoSeguimiento(estadoSeguimiento)
                .salioDeAtencion(estadoSeguimiento == EstadoSeguimiento.SALIO_DE_ATENCION)
                .topico(topic)
                .particion(partition)
                .offsetKafka(offset)
                .eventKey(key)
                .fechaEvento(event.getFechaEvento())
                .fechaProcesamiento(Instant.now())
                .build();

        return repository.save(historial);
    }

    @Transactional(readOnly = true)
    public List<HistorialEstadoSolicitud> listarHistorial(String eventId, Long solicitudId) {
        if (eventId != null && !eventId.isBlank()) {
            return repository.findByEventId(eventId);
        }
        if (solicitudId != null) {
            return repository.findBySolicitudIdOrderByFechaProcesamientoDesc(solicitudId);
        }
        return repository.findAllByOrderByFechaProcesamientoDesc();
    }
}
