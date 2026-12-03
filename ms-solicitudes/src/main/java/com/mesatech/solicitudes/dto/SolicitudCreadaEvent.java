package com.mesatech.solicitudes.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Contrato JSON para el tópico Kafka: mesatech.solicitudes.creadas
 * Omite datos personales (nombre/correo del solicitante) para resguardar privacidad en logs y eventos.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SolicitudCreadaEvent {

    @NotBlank(message = "eventId es obligatorio")
    @Size(min = 8, max = 64, message = "eventId debe tener entre 8 y 64 caracteres")
    private String eventId;

    @NotBlank(message = "tipoEvento es obligatorio")
    @Pattern(regexp = "^SOLICITUD_CREADA$", message = "tipoEvento debe ser SOLICITUD_CREADA")
    private String tipoEvento;

    @NotNull(message = "fechaEvento es obligatoria en formato ISO-8601 UTC")
    private Instant fechaEvento;

    @NotNull(message = "solicitudId es obligatorio")
    @Positive(message = "solicitudId debe ser mayor que cero")
    private Long solicitudId;

    @NotNull(message = "categoriaId es obligatorio")
    @Positive(message = "categoriaId debe ser mayor que cero")
    private Long categoriaId;

    @NotBlank(message = "prioridad es obligatoria")
    @Pattern(
            regexp = "^(?i)(ALTA|MEDIA|BAJA|CRITICA|URGENTE)$",
            message = "prioridad debe ser un valor permitido (ALTA, MEDIA, BAJA, CRITICA o URGENTE)"
    )
    private String prioridad;

    @NotBlank(message = "estadoInicial es obligatorio")
    @Pattern(regexp = "^CREADA$", message = "estadoInicial debe ser CREADA")
    private String estadoInicial;
}
