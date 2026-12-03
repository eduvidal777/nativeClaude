package com.mesatech.catalogo.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Contrato JSON para el tópico Kafka: mesatech.prioridades.renombradas
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrioridadRenombradaEvent {

    @NotBlank(message = "eventId es obligatorio")
    @Size(min = 8, max = 64, message = "eventId debe tener entre 8 y 64 caracteres")
    private String eventId;

    @NotBlank(message = "tipoEvento es obligatorio")
    @Pattern(regexp = "^PRIORIDAD_RENOMBRADA$", message = "tipoEvento debe ser PRIORIDAD_RENOMBRADA")
    private String tipoEvento;

    @NotNull(message = "fechaEvento es obligatoria en formato ISO-8601 UTC")
    private Instant fechaEvento;

    @NotNull(message = "prioridadId es obligatorio")
    @Positive(message = "prioridadId debe ser mayor que cero")
    private Long prioridadId;

    @NotBlank(message = "nombreAnterior es obligatorio")
    @Size(min = 2, max = 80, message = "nombreAnterior debe tener entre 2 y 80 caracteres")
    @Pattern(
            regexp = "^[\\p{L}\\p{N}\\s\\-_]{2,80}$",
            message = "nombreAnterior contiene caracteres no permitidos"
    )
    private String nombreAnterior;

    @NotBlank(message = "nombreNuevo es obligatorio")
    @Size(min = 2, max = 80, message = "nombreNuevo debe tener entre 2 y 80 caracteres")
    @Pattern(
            regexp = "^[\\p{L}\\p{N}\\s\\-_]{2,80}$",
            message = "nombreNuevo contiene caracteres no permitidos"
    )
    private String nombreNuevo;

    @NotNull(message = "nivel es obligatorio")
    @Min(value = 1, message = "nivel debe estar entre 1 y 10")
    @Max(value = 10, message = "nivel debe estar entre 1 y 10")
    private Integer nivel;
}
