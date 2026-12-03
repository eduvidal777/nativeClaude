package com.mesatech.solicitudes.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Contrato JSON para el tópico Kafka: mesatech.solicitudes.estado-cambiado
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SolicitudEstadoCambiadoEvent {

    @NotBlank(message = "eventId es obligatorio")
    @Size(min = 8, max = 64, message = "eventId debe tener entre 8 y 64 caracteres")
    private String eventId;

    @NotBlank(message = "tipoEvento es obligatorio")
    @Pattern(regexp = "^SOLICITUD_ESTADO_CAMBIADO$", message = "tipoEvento debe ser SOLICITUD_ESTADO_CAMBIADO")
    private String tipoEvento;

    @NotNull(message = "fechaEvento es obligatoria en formato ISO-8601 UTC")
    private Instant fechaEvento;

    @NotNull(message = "solicitudId es obligatorio")
    @Positive(message = "solicitudId debe ser mayor que cero")
    private Long solicitudId;

    @NotBlank(message = "estadoAnterior es obligatorio")
    @Pattern(
            regexp = "^(CREADA|ASIGNADA|EN_PROCESO|RESUELTA|CERRADA|CANCELADA)$",
            message = "estadoAnterior no es un estado válido del dominio"
    )
    private String estadoAnterior;

    @NotBlank(message = "estadoNuevo es obligatorio")
    @Pattern(
            regexp = "^(CREADA|ASIGNADA|EN_PROCESO|RESUELTA|CERRADA|CANCELADA)$",
            message = "estadoNuevo no es un estado válido del dominio"
    )
    private String estadoNuevo;
}
