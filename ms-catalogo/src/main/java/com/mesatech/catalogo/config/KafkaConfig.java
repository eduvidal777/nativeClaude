package com.mesatech.catalogo.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.mesatech.catalogo.dto.PrioridadRenombradaEvent;
import com.mesatech.catalogo.logging.OperationalLogService;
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
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableKafka
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.kafka.consumer.group-id}")
    private String groupId;

    @Value("${app.kafka.concurrency.prioridades:3}")
    private Integer concurrency;

    @Bean
    public ConsumerFactory<String, PrioridadRenombradaEvent> prioridadConsumerFactory() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        JsonDeserializer<PrioridadRenombradaEvent> jsonDeserializer =
                new JsonDeserializer<>(PrioridadRenombradaEvent.class, mapper, false);
        jsonDeserializer.addTrustedPackages("com.mesatech.*");
        jsonDeserializer.setUseTypeMapperForKey(false);

        ErrorHandlingDeserializer<PrioridadRenombradaEvent> valueDeserializer =
                new ErrorHandlingDeserializer<>(jsonDeserializer);

        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        return new DefaultKafkaConsumerFactory<>(
                props,
                new StringDeserializer(),
                valueDeserializer
        );
    }

    @Bean(name = "prioridadKafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, PrioridadRenombradaEvent>
    prioridadKafkaListenerContainerFactory(
            ConsumerFactory<String, PrioridadRenombradaEvent> prioridadConsumerFactory,
            OperationalLogService operationalLogService
    ) {
        ConcurrentKafkaListenerContainerFactory<String, PrioridadRenombradaEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(prioridadConsumerFactory);
        factory.setConcurrency(concurrency);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);

        // Reintento acotado para fallos transitorios (3 reintentos cada 1000 ms).
        // Si tras 3 reintentos falla (o si falla deserialización), registra el rechazo y avanza el offset.
        DefaultErrorHandler errorHandler = new DefaultErrorHandler((record, ex) -> {
            String causeMsg = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
            operationalLogService.logConsumeRejection(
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

        // Errores de deserialización o formato no se reintentan
        errorHandler.addNotRetryableExceptions(
                org.springframework.kafka.support.serializer.DeserializationException.class,
                org.springframework.messaging.converter.MessageConversionException.class
        );
        factory.setCommonErrorHandler(errorHandler);
        return factory;
    }
}
