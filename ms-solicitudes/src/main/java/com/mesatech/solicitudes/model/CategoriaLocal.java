package com.mesatech.solicitudes.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Copia local de categorías recibidas vía RabbitMQ (EP2).
 * Conserva exactamente el categoriaId original de RDS Catálogo sin clave autogenerada.
 */
@Entity
@Table(name = "categoria_local")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoriaLocal {

    @Id
    @Column(name = "categoria_id", nullable = false)
    private Long categoriaId;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(name = "event_id_origen", nullable = false, length = 64)
    private String eventIdOrigen;

    @Column(name = "fecha_evento_origen", nullable = false)
    private Instant fechaEventoOrigen;

    @Column(name = "fecha_sincronizacion", nullable = false)
    private Instant fechaSincronizacion;
}
