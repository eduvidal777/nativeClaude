package com.mesatech.catalogo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CategoriaRequest {

    @NotBlank(message = "El nombre de la categoría es obligatorio")
    @Size(min = 2, max = 120, message = "El nombre de la categoría debe tener entre 2 y 120 caracteres")
    private String nombre;

    @Size(max = 255, message = "La descripción admite hasta 255 caracteres")
    private String descripcion;

    private Boolean activa = true;
}
