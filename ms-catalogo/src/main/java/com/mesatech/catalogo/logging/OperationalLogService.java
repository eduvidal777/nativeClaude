package com.mesatech.catalogo.logging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Emite logs operativos estructurados en JSONL (sin tokens, contraseñas ni datos personales)
 * hacia logs/operacion-catalogo.jsonl y consola.
 */
@Service
public class OperationalLogService {

    private static final Logger OPERACION_LOG = LoggerFactory.getLogger("OPERACION_LOGGER");
    private static final String SERVICE_NAME = "ms-catalogo";
    private final ObjectMapper objectMapper = new ObjectMapper();

    public void logPublishConfirmed(String topic, Integer partition, Long offset, String key, String eventId, String broker) {
        Map<String, Object> entry = base("INFO");
        entry.put("broker", broker);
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

    public void logPublishFailed(String topic, String key, String eventId, String broker, String reason) {
        Map<String, Object> entry = base("ERROR");
        entry.put("broker", broker);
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
