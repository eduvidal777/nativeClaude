package com.mesatech.catalogo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Contrato mínimo del evento RabbitMQ (EP2):
 * eventId, tipoEvento, fechaEvento (ISO-8601 UTC), categoriaId y nombre.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoriaCreadaEvent {
    private String eventId;
    private String tipoEvento;
    private Instant fechaEvento;
    private Long categoriaId;
    private String nombre;
}
