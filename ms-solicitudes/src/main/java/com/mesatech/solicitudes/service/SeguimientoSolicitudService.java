package com.mesatech.solicitudes.service;

import com.mesatech.solicitudes.dto.SolicitudCreadaEvent;
import com.mesatech.solicitudes.model.SeguimientoSolicitud;
import com.mesatech.solicitudes.model.TipoAtencion;
import com.mesatech.solicitudes.repository.SeguimientoSolicitudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class SeguimientoSolicitudService {

    private final SeguimientoSolicitudRepository repository;

    public SeguimientoSolicitudService(SeguimientoSolicitudRepository repository) {
        this.repository = repository;
    }

    /**
     * Regla de negocio EP3 (Tópico 1 - Creación de solicitud):
     * - Prioridad ALTA -> ATENCION_PREFERENTE (requiereAtencionPreferente = true)
     * - Demás prioridades válidas -> ATENCION_NORMAL (requiereAtencionPreferente = false)
     */
    public TipoAtencion clasificarPrioridad(String prioridad) {
        if (prioridad != null && "ALTA".equals(prioridad.trim().toUpperCase(Locale.ROOT))) {
            return TipoAtencion.ATENCION_PREFERENTE;
        }
        return TipoAtencion.ATENCION_NORMAL;
    }

    @Transactional
    public SeguimientoSolicitud procesarSolicitudCreada(
            SolicitudCreadaEvent event,
            String topic,
            int partition,
            long offset,
            String key
    ) {
        TipoAtencion tipoAtencion = clasificarPrioridad(event.getPrioridad());

        SeguimientoSolicitud seguimiento = SeguimientoSolicitud.builder()
                .eventId(event.getEventId())
                .solicitudId(event.getSolicitudId())
                .prioridad(event.getPrioridad().trim().toUpperCase(Locale.ROOT))
                .tipoAtencion(tipoAtencion)
                .requiereAtencionPreferente(tipoAtencion == TipoAtencion.ATENCION_PREFERENTE)
                .topico(topic)
                .particion(partition)
                .offsetKafka(offset)
                .eventKey(key)
                .fechaEvento(event.getFechaEvento())
                .fechaProcesamiento(Instant.now())
                .build();

        return repository.save(seguimiento);
    }

    @Transactional(readOnly = true)
    public List<SeguimientoSolicitud> listarSeguimientos(String eventId, Long solicitudId) {
        if (eventId != null && !eventId.isBlank()) {
            return repository.findByEventId(eventId);
        }
        if (solicitudId != null) {
            return repository.findBySolicitudIdOrderByFechaProcesamientoDesc(solicitudId);
        }
        return repository.findAllByOrderByFechaProcesamientoDesc();
    }
}
