package com.mesatech.solicitudes.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.mesatech.solicitudes.dto.SolicitudCreadaEvent;
import com.mesatech.solicitudes.dto.SolicitudEstadoCambiadoEvent;
import com.mesatech.solicitudes.logging.OperationalLogService;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableKafka
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${app.kafka.groups.solicitudes-creadas}")
    private String groupSolicitudesCreadas;

    @Value("${app.kafka.groups.estado-cambiado}")
    private String groupEstadoCambiado;

    @Value("${app.kafka.concurrency.solicitudes-creadas:3}")
    private Integer concurrencySolicitudesCreadas;

    @Value("${app.kafka.concurrency.estado-cambiado:3}")
    private Integer concurrencyEstadoCambiado;

    private ObjectMapper kafkaObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }

    private <T> ConsumerFactory<String, T> buildConsumerFactory(String groupId, Class<T> targetClass) {
        JsonDeserializer<T> jsonDeserializer = new JsonDeserializer<>(targetClass, kafkaObjectMapper(), false);
        jsonDeserializer.addTrustedPackages("com.mesatech.*");
        jsonDeserializer.setUseTypeMapperForKey(false);

        ErrorHandlingDeserializer<T> errorHandlingDeserializer = new ErrorHandlingDeserializer<>(jsonDeserializer);

        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        return new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), errorHandlingDeserializer);
    }

    private DefaultErrorHandler buildErrorHandler(String groupId, OperationalLogService logService) {
        DefaultErrorHandler handler = new DefaultErrorHandler((record, ex) -> {
            String causeMsg = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
            logService.logConsumeRejection(
                    groupId,
                    record.topic(),
                    record.partition(),
                    record.offset(),
                    record.key() != null ? record.key().toString() : null,
                    null,
                    "payload",
                    "Error tras reintentos o deserialización: " + causeMsg
            );
        }, new FixedBackOff(1000L, 3L));

        handler.addNotRetryableExceptions(DeserializationException.class, MessageConversionException.class);
        return handler;
    }

    @Bean(name = "solicitudCreadaKafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, SolicitudCreadaEvent>
    solicitudCreadaKafkaListenerContainerFactory(OperationalLogService logService) {
        ConcurrentKafkaListenerContainerFactory<String, SolicitudCreadaEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(buildConsumerFactory(groupSolicitudesCreadas, SolicitudCreadaEvent.class));
        factory.setConcurrency(concurrencySolicitudesCreadas);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        factory.setCommonErrorHandler(buildErrorHandler(groupSolicitudesCreadas, logService));
        return factory;
    }

    @Bean(name = "solicitudEstadoKafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, SolicitudEstadoCambiadoEvent>
    solicitudEstadoKafkaListenerContainerFactory(OperationalLogService logService) {
        ConcurrentKafkaListenerContainerFactory<String, SolicitudEstadoCambiadoEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(buildConsumerFactory(groupEstadoCambiado, SolicitudEstadoCambiadoEvent.class));
        factory.setConcurrency(concurrencyEstadoCambiado);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        factory.setCommonErrorHandler(buildErrorHandler(groupEstadoCambiado, logService));
        return factory;
    }
}
