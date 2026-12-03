package com.mesatech.solicitudes.messaging;

import com.mesatech.solicitudes.dto.EventoRechazadoEvent;
import com.mesatech.solicitudes.dto.SolicitudEstadoCambiadoEvent;
import com.mesatech.solicitudes.logging.OperationalLogService;
import com.mesatech.solicitudes.model.HistorialEstadoSolicitud;
import com.mesatech.solicitudes.service.HistorialEstadoService;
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
public class SolicitudEstadoListener {

    private final Validator validator;
    private final HistorialEstadoService historialEstadoService;
    private final SolicitudesKafkaProducer kafkaProducer;
    private final OperationalLogService operationalLogService;

    @Value("${app.kafka.groups.estado-cambiado}")
    private String groupId;

    @Value("${app.kafka.consumer-delay-ms:0}")
    private long consumerDelayMs;

    public SolicitudEstadoListener(
            Validator validator,
            HistorialEstadoService historialEstadoService,
            SolicitudesKafkaProducer kafkaProducer,
            OperationalLogService operationalLogService
    ) {
        this.validator = validator;
        this.historialEstadoService = historialEstadoService;
        this.kafkaProducer = kafkaProducer;
        this.operationalLogService = operationalLogService;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.estado-cambiado}",
            groupId = "${app.kafka.groups.estado-cambiado}",
            containerFactory = "solicitudEstadoKafkaListenerContainerFactory"
    )
    public void consumirEstadoCambiado(ConsumerRecord<String, SolicitudEstadoCambiadoEvent> record) {
        String topic = record.topic();
        int partition = record.partition();
        long offset = record.offset();
        String key = record.key();
        SolicitudEstadoCambiadoEvent event = record.value();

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

        Set<ConstraintViolation<SolicitudEstadoCambiadoEvent>> violations = validator.validate(event);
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

        if (event.getEstadoAnterior().equals(event.getEstadoNuevo())) {
            rechazar(topic, partition, offset, key, event.getEventId(),
                    "estadoNuevo", "estadoNuevo debe ser diferente a estadoAnterior");
            return;
        }

        if ("RESUELTA".equals(event.getEstadoNuevo()) && !"EN_PROCESO".equals(event.getEstadoAnterior())) {
            rechazar(topic, partition, offset, key, event.getEventId(),
                    "estadoNuevo", "No se permite pasar a RESUELTA si estadoAnterior no es EN_PROCESO");
            return;
        }

        HistorialEstadoSolicitud guardado = historialEstadoService.procesarCambioEstado(
                event, topic, partition, offset, key != null ? key : String.valueOf(event.getSolicitudId())
        );

        operationalLogService.logConsumeSuccess(
                groupId,
                topic,
                partition,
                offset,
                key,
                event.getEventId(),
                guardado.getEstadoSeguimiento().name(),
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
