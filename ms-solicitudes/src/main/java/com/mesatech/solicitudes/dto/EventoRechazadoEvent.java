package com.mesatech.solicitudes.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventoRechazadoEvent {
    private Instant fechaRechazoUtc;
    private String servicio;
    private String grupoConsumidor;
    private String topicoOrigen;
    private Integer particionOrigen;
    private Long offsetOrigen;
    private String eventKey;
    private String eventId;
    private String campo;
    private String motivo;
}
