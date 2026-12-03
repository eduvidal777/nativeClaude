package com.mesatech.solicitudes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CrearSolicitudRequest {

    @NotBlank(message = "El título es obligatorio")
    @Size(min = 3, max = 150, message = "El título debe tener entre 3 y 150 caracteres")
    private String titulo;

    @NotBlank(message = "La descripción es obligatoria")
    @Size(min = 5, max = 1000, message = "La descripción debe tener entre 5 y 1000 caracteres")
    private String descripcion;

    @NotNull(message = "categoriaId es obligatorio")
    @Positive(message = "categoriaId debe ser mayor que cero")
    private Long categoriaId;

    @NotBlank(message = "La prioridad es obligatoria")
    @Size(min = 2, max = 80, message = "La prioridad debe tener entre 2 y 80 caracteres")
    private String prioridad;
}
