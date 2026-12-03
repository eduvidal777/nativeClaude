package com.mesatech.catalogo.messaging;

import com.mesatech.catalogo.dto.CategoriaCreadaEvent;
import com.mesatech.catalogo.logging.OperationalLogService;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class CategoriaRabbitPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final OperationalLogService operationalLogService;

    @Value("${app.rabbitmq.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.routing-key}")
    private String routingKey;

    public CategoriaRabbitPublisher(
            RabbitTemplate rabbitTemplate,
            OperationalLogService operationalLogService
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.operationalLogService = operationalLogService;
    }

    public void publicarCategoriaCreada(CategoriaCreadaEvent event) {
        CorrelationData correlationData = new CorrelationData(event.getEventId());
        String key = String.valueOf(event.getCategoriaId());

        try {
            rabbitTemplate.convertAndSend(
                    exchange,
                    routingKey,
                    event,
                    message -> {
                        message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                        message.getMessageProperties().setMessageId(event.getEventId());
                        return message;
                    },
                    correlationData
            );

            CorrelationData.Confirm confirm = correlationData.getFuture().get(10, TimeUnit.SECONDS);

            if (!confirm.isAck()) {
                String reason = "RabbitMQ no confirmó la publicación: " + confirm.getReason();
                operationalLogService.logPublishFailed(exchange + "/" + routingKey, key, event.getEventId(), "rabbitmq", reason);
                throw new AmqpException(reason);
            }

            if (correlationData.getReturned() != null) {
                String reason = "RabbitMQ retornó el mensaje por falta de ruta/cola para routingKey " + routingKey;
                operationalLogService.logPublishFailed(exchange + "/" + routingKey, key, event.getEventId(), "rabbitmq", reason);
                throw new AmqpException(reason);
            }

            operationalLogService.logPublishConfirmed(exchange + "/" + routingKey, null, null, key, event.getEventId(), "rabbitmq");

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            operationalLogService.logPublishFailed(exchange + "/" + routingKey, key, event.getEventId(), "rabbitmq", "Interrumpido esperando confirm");
            throw new AmqpException("Se interrumpió la espera de confirmación en RabbitMQ", e);
        } catch (ExecutionException | TimeoutException e) {
            operationalLogService.logPublishFailed(exchange + "/" + routingKey, key, event.getEventId(), "rabbitmq", e.getMessage());
            throw new AmqpException("No se pudo confirmar la publicación en RabbitMQ", e);
        } catch (AmqpException e) {
            operationalLogService.logPublishFailed(exchange + "/" + routingKey, key, event.getEventId(), "rabbitmq", e.getMessage());
            throw e;
        }
    }
}
