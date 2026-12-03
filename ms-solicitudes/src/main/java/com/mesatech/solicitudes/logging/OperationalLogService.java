package com.mesatech.solicitudes.logging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Emite logs operativos JSONL (fecha UTC, nivel, servicio, grupo, tópico, partición, offset, key, eventId, resultado).
 * Omite tokens, contraseñas y datos personales.
 */
@Service
public class OperationalLogService {

    private static final Logger OPERACION_LOG = LoggerFactory.getLogger("OPERACION_LOGGER");
    private static final String SERVICE_NAME = "ms-solicitudes";
    private final ObjectMapper objectMapper = new ObjectMapper();

    public void logPublishConfirmed(String topic, Integer partition, Long offset, String key, String eventId) {
        Map<String, Object> entry = base("INFO");
        entry.put("broker", "kafka");
        entry.put("direction", "PRODUCER");
        entry.put("groupId", null);
        entry.put("topic", topic);
        entry.put("partition", partition);
        entry.put("offset", offset);
        entry.put("key", key);
        entry.put("eventId", eventId);
        entry.put("result", "PUBLISHED");
        write(entry);
    }

    public void logPublishFailed(String topic, String key, String eventId, String reason) {
        Map<String, Object> entry = base("ERROR");
        entry.put("broker", "kafka");
        entry.put("direction", "PRODUCER");
        entry.put("groupId", null);
        entry.put("topic", topic);
        entry.put("partition", null);
        entry.put("offset", null);
        entry.put("key", key);
        entry.put("eventId", eventId);
        entry.put("result", "PUBLISH_FAILED");
        entry.put("reason", reason);
        write(entry);
    }

    public void logConsumeSuccess(
            String groupId,
            String topic,
            Integer partition,
            Long offset,
            String key,
            String eventId,
            String decision,
            Long persistedRecordId
    ) {
        Map<String, Object> entry = base("INFO");
        entry.put("direction", "CONSUMER");
        entry.put("groupId", groupId);
        entry.put("topic", topic);
        entry.put("partition", partition);
        entry.put("offset", offset);
        entry.put("key", key);
        entry.put("eventId", eventId);
        entry.put("result", "PROCESSED");
        entry.put("decision", decision);
        entry.put("persistedRecordId", persistedRecordId);
        write(entry);
    }

    public void logConsumeRejection(
            String groupId,
            String topic,
            Integer partition,
            Long offset,
            String key,
            String eventId,
            String field,
            String reason
    ) {
        Map<String, Object> entry = base("WARN");
        entry.put("direction", "CONSUMER");
        entry.put("groupId", groupId);
        entry.put("topic", topic);
        entry.put("partition", partition);
        entry.put("offset", offset);
        entry.put("key", key);
        entry.put("eventId", eventId);
        entry.put("result", "REJECTED");
        entry.put("field", field);
        entry.put("reason", reason);
        write(entry);
    }

    public void logRabbitConsumeSuccess(String queue, String key, String eventId, Long categoriaId) {
        Map<String, Object> entry = base("INFO");
        entry.put("broker", "rabbitmq");
        entry.put("direction", "CONSUMER");
        entry.put("groupId", "rabbitmq-solicitudes-consumer");
        entry.put("topic", queue);
        entry.put("partition", null);
        entry.put("offset", null);
        entry.put("key", key);
        entry.put("eventId", eventId);
        entry.put("result", "PROCESSED");
        entry.put("decision", "CATEGORIA_LOCAL_GUARDADA");
        entry.put("persistedRecordId", categoriaId);
        write(entry);
    }

    private Map<String, Object> base(String level) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("timestampUtc", Instant.now().toString());
        map.put("level", level);
        map.put("service", SERVICE_NAME);
        return map;
    }

    private void write(Map<String, Object> entry) {
        try {
            OPERACION_LOG.info(objectMapper.writeValueAsString(entry));
        } catch (JsonProcessingException e) {
            OPERACION_LOG.error("{\"timestampUtc\":\"{}\",\"level\":\"ERROR\",\"service\":\"{}\",\"result\":\"LOG_SERIALIZATION_ERROR\"}",
                    Instant.now(), SERVICE_NAME);
        }
    }
}
