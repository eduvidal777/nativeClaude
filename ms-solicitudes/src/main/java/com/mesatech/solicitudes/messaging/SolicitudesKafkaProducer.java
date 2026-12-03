package com.mesatech.solicitudes.messaging;

import com.mesatech.solicitudes.dto.EventoRechazadoEvent;
import com.mesatech.solicitudes.dto.SolicitudCreadaEvent;
import com.mesatech.solicitudes.dto.SolicitudEstadoCambiadoEvent;
import com.mesatech.solicitudes.logging.OperationalLogService;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class SolicitudesKafkaProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final OperationalLogService operationalLogService;

    @Value("${app.kafka.topics.solicitudes-creadas}")
    private String topicSolicitudesCreadas;

    @Value("${app.kafka.topics.estado-cambiado}")
    private String topicEstadoCambiado;

    @Value("${app.kafka.topics.eventos-rechazados}")
    private String topicRechazados;

    public SolicitudesKafkaProducer(
            KafkaTemplate<String, Object> kafkaTemplate,
            OperationalLogService operationalLogService
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.operationalLogService = operationalLogService;
    }

    public SendResult<String, Object> publicarSolicitudCreada(SolicitudCreadaEvent event) {
        String key = String.valueOf(event.getSolicitudId());
        return enviarConConfirmacion(topicSolicitudesCreadas, key, event.getEventId(), event);
    }

    public SendResult<String, Object> publicarEstadoCambiado(SolicitudEstadoCambiadoEvent event) {
        String key = String.valueOf(event.getSolicitudId());
        return enviarConConfirmacion(topicEstadoCambiado, key, event.getEventId(), event);
    }

    public void publicarEventoRechazado(EventoRechazadoEvent rechazo) {
        String key = rechazo.getEventKey() != null ? rechazo.getEventKey() : "unknown";
        kafkaTemplate.send(topicRechazados, key, rechazo);
    }

    private SendResult<String, Object> enviarConConfirmacion(
            String topic,
            String key,
            String eventId,
            Object payload
    ) {
        try {
            SendResult<String, Object> result = kafkaTemplate
                    .send(topic, key, payload)
                    .get(10, TimeUnit.SECONDS);

            RecordMetadata meta = result.getRecordMetadata();
            operationalLogService.logPublishConfirmed(
                    meta.topic(),
                    meta.partition(),
                    meta.offset(),
                    key,
                    eventId
            );
            return result;
        } catch (Exception e) {
            operationalLogService.logPublishFailed(topic, key, eventId, e.getMessage());
            throw new IllegalStateException("No se pudo confirmar publicación en Kafka para tópico " + topic, e);
        }
    }
}
