package com.mesatech.catalogo.service;

import com.mesatech.catalogo.dto.PrioridadRenombradaEvent;
import com.mesatech.catalogo.model.AuditoriaCambioPrioridad;
import com.mesatech.catalogo.model.ClasificacionCambioPrioridad;
import com.mesatech.catalogo.repository.AuditoriaCambioPrioridadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class AuditoriaPrioridadService {

    private final AuditoriaCambioPrioridadRepository repository;

    public AuditoriaPrioridadService(AuditoriaCambioPrioridadRepository repository) {
        this.repository = repository;
    }

    /**
     * Regla de negocio EP3:
     * - Si la diferencia entre nombreAnterior y nombreNuevo es solo de mayúsculas o espacios,
     *   se registra como CORRECCION_FORMATO (requiereRevision = false).
     * - Si el cambio va más allá de mayúsculas o espacios,
     *   se registra como REQUIERE_REVISION_CATALOGO (requiereRevision = true).
     */
    public ClasificacionCambioPrioridad clasificarCambio(String nombreAnterior, String nombreNuevo) {
        String normAnterior = normalizarFormato(nombreAnterior);
        String normNuevo = normalizarFormato(nombreNuevo);
        if (normAnterior.equals(normNuevo)) {
            return ClasificacionCambioPrioridad.CORRECCION_FORMATO;
        }
        return ClasificacionCambioPrioridad.REQUIERE_REVISION_CATALOGO;
    }

    private String normalizarFormato(String valor) {
        return valor == null ? "" : valor.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    @Transactional
    public AuditoriaCambioPrioridad procesarCambioNombre(
            PrioridadRenombradaEvent event,
            String topic,
            int partition,
            long offset,
            String key
    ) {
        ClasificacionCambioPrioridad clasificacion = clasificarCambio(
                event.getNombreAnterior(),
                event.getNombreNuevo()
        );

        AuditoriaCambioPrioridad auditoria = AuditoriaCambioPrioridad.builder()
                .eventId(event.getEventId())
                .prioridadId(event.getPrioridadId())
                .nombreAnterior(event.getNombreAnterior())
                .nombreNuevo(event.getNombreNuevo())
                .clasificacion(clasificacion)
                .requiereRevision(clasificacion == ClasificacionCambioPrioridad.REQUIERE_REVISION_CATALOGO)
                .topico(topic)
                .particion(partition)
                .offsetKafka(offset)
                .eventKey(key)
                .fechaEvento(event.getFechaEvento())
                .fechaProcesamiento(Instant.now())
                .build();

        return repository.save(auditoria);
    }

    @Transactional(readOnly = true)
    public List<AuditoriaCambioPrioridad> listarAuditorias(String eventId, Long prioridadId) {
        if (eventId != null && !eventId.isBlank()) {
            return repository.findByEventId(eventId);
        }
        if (prioridadId != null) {
            return repository.findByPrioridadIdOrderByFechaProcesamientoDesc(prioridadId);
        }
        return repository.findAllByOrderByFechaProcesamientoDesc();
    }
}
