package com.mesatech.catalogo.messaging;

import com.mesatech.catalogo.dto.EventoRechazadoEvent;
import com.mesatech.catalogo.dto.PrioridadRenombradaEvent;
import com.mesatech.catalogo.logging.OperationalLogService;
import com.mesatech.catalogo.model.AuditoriaCambioPrioridad;
import com.mesatech.catalogo.service.AuditoriaPrioridadService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class PrioridadRenombradaListener {

    private final Validator validator;
    private final AuditoriaPrioridadService auditoriaPrioridadService;
    private final PrioridadKafkaProducer prioridadKafkaProducer;
    private final OperationalLogService operationalLogService;

    @Value("${spring.kafka.consumer.group-id}")
    private String groupId;

    @Value("${app.kafka.consumer-delay-ms:0}")
    private long consumerDelayMs;

    public PrioridadRenombradaListener(
            Validator validator,
            AuditoriaPrioridadService auditoriaPrioridadService,
            PrioridadKafkaProducer prioridadKafkaProducer,
            OperationalLogService operationalLogService
    ) {
        this.validator = validator;
        this.auditoriaPrioridadService = auditoriaPrioridadService;
        this.prioridadKafkaProducer = prioridadKafkaProducer;
        this.operationalLogService = operationalLogService;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.prioridades-renombradas}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "prioridadKafkaListenerContainerFactory"
    )
    public void consumirPrioridadRenombrada(ConsumerRecord<String, PrioridadRenombradaEvent> record) {
        String topic = record.topic();
        int partition = record.partition();
        long offset = record.offset();
        String key = record.key();
        PrioridadRenombradaEvent event = record.value();

        if (consumerDelayMs > 0) {
            try {
                Thread.sleep(consumerDelayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        if (event == null) {
            rechazar(topic, partition, offset, key, null, "payload", "El payload del evento es nulo");
            return;
        }

        Set<ConstraintViolation<PrioridadRenombradaEvent>> violations = validator.validate(event);
        if (!violations.isEmpty()) {
            String fields = violations.stream()
                    .map(v -> v.getPropertyPath().toString())
                    .distinct()
                    .collect(Collectors.joining(", "));
            String reasons = violations.stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .collect(Collectors.joining("; "));
            rechazar(topic, partition, offset, key, event.getEventId(), fields, reasons);
            return;
        }

        // Validación de dominio adicional: debe existir un cambio real entre nombreAnterior y nombreNuevo
        if (event.getNombreAnterior().equals(event.getNombreNuevo())) {
            rechazar(topic, partition, offset, key, event.getEventId(),
                    "nombreNuevo", "nombreNuevo no puede ser exactamente igual a nombreAnterior");
            return;
        }

        AuditoriaCambioPrioridad guardada = auditoriaPrioridadService.procesarCambioNombre(
                event, topic, partition, offset, key != null ? key : String.valueOf(event.getPrioridadId())
        );

        operationalLogService.logConsumeSuccess(
                groupId,
                topic,
                partition,
                offset,
                key,
                event.getEventId(),
                guardada.getClasificacion().name(),
                guardada.getId()
        );
    }

    private void rechazar(
            String topic,
            int partition,
            long offset,
            String key,
            String eventId,
            String field,
            String reason
    ) {
        operationalLogService.logConsumeRejection(groupId, topic, partition, offset, key, eventId, field, reason);
        prioridadKafkaProducer.publicarEventoRechazado(EventoRechazadoEvent.builder()
                .fechaRechazoUtc(Instant.now())
                .servicio("ms-catalogo")
                .grupoConsumidor(groupId)
                .topicoOrigen(topic)
                .particionOrigen(partition)
                .offsetOrigen(offset)
                .eventKey(key)
                .eventId(eventId)
                .campo(field)
                .motivo(reason)
                .build());
    }
}
