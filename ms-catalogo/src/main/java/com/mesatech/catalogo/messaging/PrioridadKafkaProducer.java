package com.mesatech.catalogo.messaging;

import com.mesatech.catalogo.dto.EventoRechazadoEvent;
import com.mesatech.catalogo.dto.PrioridadRenombradaEvent;
import com.mesatech.catalogo.logging.OperationalLogService;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class PrioridadKafkaProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final OperationalLogService operationalLogService;

    @Value("${app.kafka.topics.prioridades-renombradas}")
    private String topicPrioridades;

    @Value("${app.kafka.topics.eventos-rechazados}")
    private String topicRechazados;

    public PrioridadKafkaProducer(
            KafkaTemplate<String, Object> kafkaTemplate,
            OperationalLogService operationalLogService
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.operationalLogService = operationalLogService;
    }

    public SendResult<String, Object> publicarPrioridadRenombrada(PrioridadRenombradaEvent event) {
        String key = String.valueOf(event.getPrioridadId());
        try {
            SendResult<String, Object> result = kafkaTemplate
                    .send(topicPrioridades, key, event)
                    .get(10, TimeUnit.SECONDS);

            RecordMetadata meta = result.getRecordMetadata();
            operationalLogService.logPublishConfirmed(
                    meta.topic(),
                    meta.partition(),
                    meta.offset(),
                    key,
                    event.getEventId(),
                    "kafka"
            );
            return result;
        } catch (Exception e) {
            operationalLogService.logPublishFailed(topicPrioridades, key, event.getEventId(), "kafka", e.getMessage());
            throw new IllegalStateException("No se pudo publicar el evento de prioridad en Kafka", e);
        }
    }

    public void publicarEventoRechazado(EventoRechazadoEvent rechazo) {
        String key = rechazo.getEventKey() != null ? rechazo.getEventKey() : "unknown";
        kafkaTemplate.send(topicRechazados, key, rechazo);
    }
}
