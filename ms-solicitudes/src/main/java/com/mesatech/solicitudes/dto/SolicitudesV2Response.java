package com.mesatech.solicitudes.dto;

import com.mesatech.solicitudes.model.Solicitud;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Respuesta extendida para la versión v2 de consulta de solicitudes (coexiste con v1).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SolicitudesV2Response {
    private String apiVersion;
    private Instant generatedAtUtc;
    private int total;
    private long atencionPreferenteCount;
    private Map<String, Long> resumenPorEstado;
    private List<Solicitud> solicitudes;
}
