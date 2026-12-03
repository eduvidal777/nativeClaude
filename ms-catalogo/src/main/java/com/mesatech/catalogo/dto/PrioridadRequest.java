package com.mesatech.catalogo.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PrioridadRequest {

    @NotBlank(message = "El nombre de la prioridad es obligatorio")
    @Size(min = 2, max = 80, message = "El nombre de la prioridad debe tener entre 2 y 80 caracteres")
    @Pattern(
            regexp = "^[\\p{L}\\p{N}\\s\\-_]{2,80}$",
            message = "El nombre de la prioridad solo admite letras, números, espacios, guiones y guion bajo"
    )
    private String nombre;

    @NotNull(message = "El nivel de prioridad es obligatorio")
    @Min(value = 1, message = "El nivel mínimo de prioridad es 1")
    @Max(value = 10, message = "El nivel máximo de prioridad es 10")
    private Integer nivel;

    @Size(max = 255, message = "La descripción admite hasta 255 caracteres")
    private String descripcion;

    private Boolean activa = true;
}
