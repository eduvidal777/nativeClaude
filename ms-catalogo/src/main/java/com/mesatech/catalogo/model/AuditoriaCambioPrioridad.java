package com.mesatech.catalogo.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(
        name = "auditoria_cambio_prioridad",
        indexes = {
                @Index(name = "idx_aud_prioridad_event_id", columnList = "event_id"),
                @Index(name = "idx_aud_prioridad_id", columnList = "prioridad_id")
        }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditoriaCambioPrioridad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Column(name = "prioridad_id", nullable = false)
    private Long prioridadId;

    @Column(name = "nombre_anterior", nullable = false, length = 80)
    private String nombreAnterior;

    @Column(name = "nombre_nuevo", nullable = false, length = 80)
    private String nombreNuevo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ClasificacionCambioPrioridad clasificacion;

    @Column(name = "requiere_revision", nullable = false)
    private Boolean requiereRevision;

    @Column(nullable = false, length = 120)
    private String topico;

    @Column(nullable = false)
    private Integer particion;

    @Column(name = "offset_kafka", nullable = false)
    private Long offsetKafka;

    @Column(name = "event_key", nullable = false, length = 64)
    private String eventKey;

    @Column(name = "fecha_evento", nullable = false)
    private Instant fechaEvento;

    @Column(name = "fecha_procesamiento", nullable = false)
    private Instant fechaProcesamiento;
}
