package com.mesatech.solicitudes.messaging;

import com.mesatech.solicitudes.dto.CategoriaCreadaMensaje;
import com.mesatech.solicitudes.logging.OperationalLogService;
import com.mesatech.solicitudes.model.CategoriaLocal;
import com.mesatech.solicitudes.service.CategoriaLocalService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CategoriaRabbitListener {

    private final CategoriaLocalService categoriaLocalService;
    private final OperationalLogService operationalLogService;

    @Value("${app.rabbitmq.queue}")
    private String queueName;

    public CategoriaRabbitListener(
            CategoriaLocalService categoriaLocalService,
            OperationalLogService operationalLogService
    ) {
        this.categoriaLocalService = categoriaLocalService;
        this.operationalLogService = operationalLogService;
    }

    @RabbitListener(queues = "${app.rabbitmq.queue}")
    public void consumirCategoriaCreada(CategoriaCreadaMensaje mensaje) {
        CategoriaLocal guardada = categoriaLocalService.guardarCopiaLocal(mensaje);
        operationalLogService.logRabbitConsumeSuccess(
                queueName,
                String.valueOf(guardada.getCategoriaId()),
                mensaje.getEventId(),
                guardada.getCategoriaId()
        );
    }
}
