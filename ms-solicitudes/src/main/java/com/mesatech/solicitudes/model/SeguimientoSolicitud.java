package com.mesatech.solicitudes.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(
        name = "seguimiento_solicitud",
        indexes = {
                @Index(name = "idx_seg_sol_event_id", columnList = "event_id"),
                @Index(name = "idx_seg_sol_solicitud_id", columnList = "solicitud_id")
        }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeguimientoSolicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Column(name = "solicitud_id", nullable = false)
    private Long solicitudId;

    @Column(nullable = false, length = 80)
    private String prioridad;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_atencion", nullable = false, length = 30)
    private TipoAtencion tipoAtencion;

    @Column(name = "requiere_atencion_preferente", nullable = false)
    private Boolean requiereAtencionPreferente;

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
