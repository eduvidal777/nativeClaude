package com.mesatech.solicitudes.dto;

import com.mesatech.solicitudes.model.EstadoSolicitud;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CambiarEstadoRequest {

    @NotNull(message = "estadoNuevo es obligatorio")
    private EstadoSolicitud estadoNuevo;

    @Size(max = 500, message = "La nota de atención admite hasta 500 caracteres")
    private String notaAtencion;
}
