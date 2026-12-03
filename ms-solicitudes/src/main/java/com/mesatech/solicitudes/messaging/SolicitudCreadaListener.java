package com.mesatech.solicitudes.messaging;

import com.mesatech.solicitudes.dto.EventoRechazadoEvent;
import com.mesatech.solicitudes.dto.SolicitudCreadaEvent;
import com.mesatech.solicitudes.logging.OperationalLogService;
import com.mesatech.solicitudes.model.SeguimientoSolicitud;
import com.mesatech.solicitudes.service.SeguimientoSolicitudService;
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
public class SolicitudCreadaListener {

    private final Validator validator;
    private final SeguimientoSolicitudService seguimientoService;
    private final SolicitudesKafkaProducer kafkaProducer;
    private final OperationalLogService operationalLogService;

    @Value("${app.kafka.groups.solicitudes-creadas}")
    private String groupId;

    @Value("${app.kafka.consumer-delay-ms:0}")
    private long consumerDelayMs;

    public SolicitudCreadaListener(
            Validator validator,
            SeguimientoSolicitudService seguimientoService,
            SolicitudesKafkaProducer kafkaProducer,
            OperationalLogService operationalLogService
    ) {
        this.validator = validator;
        this.seguimientoService = seguimientoService;
        this.kafkaProducer = kafkaProducer;
        this.operationalLogService = operationalLogService;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.solicitudes-creadas}",
            groupId = "${app.kafka.groups.solicitudes-creadas}",
            containerFactory = "solicitudCreadaKafkaListenerContainerFactory"
    )
    public void consumirSolicitudCreada(ConsumerRecord<String, SolicitudCreadaEvent> record) {
        String topic = record.topic();
        int partition = record.partition();
        long offset = record.offset();
        String key = record.key();
        SolicitudCreadaEvent event = record.value();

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

        Set<ConstraintViolation<SolicitudCreadaEvent>> violations = validator.validate(event);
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

        SeguimientoSolicitud guardado = seguimientoService.procesarSolicitudCreada(
                event, topic, partition, offset, key != null ? key : String.valueOf(event.getSolicitudId())
        );

        operationalLogService.logConsumeSuccess(
                groupId,
                topic,
                partition,
                offset,
                key,
                event.getEventId(),
                guardado.getTipoAtencion().name(),
                guardado.getId()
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
        kafkaProducer.publicarEventoRechazado(EventoRechazadoEvent.builder()
                .fechaRechazoUtc(Instant.now())
                .servicio("ms-solicitudes")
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
