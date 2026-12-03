package com.mesatech.solicitudes.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Mensaje recibido desde RabbitMQ (cola solicitudes.catalogo.queue).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CategoriaCreadaMensaje {
    private String eventId;
    private String tipoEvento;
    private Instant fechaEvento;
    private Long categoriaId;
    private String nombre;
}
