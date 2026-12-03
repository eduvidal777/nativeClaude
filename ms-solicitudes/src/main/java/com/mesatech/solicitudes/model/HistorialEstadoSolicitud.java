package com.mesatech.solicitudes.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(
        name = "historial_estado_solicitud",
        indexes = {
                @Index(name = "idx_hist_est_event_id", columnList = "event_id"),
                @Index(name = "idx_hist_est_solicitud_id", columnList = "solicitud_id")
        }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HistorialEstadoSolicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Column(name = "solicitud_id", nullable = false)
    private Long solicitudId;

    @Column(name = "estado_anterior", nullable = false, length = 30)
    private String estadoAnterior;

    @Column(name = "estado_nuevo", nullable = false, length = 30)
    private String estadoNuevo;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_seguimiento", nullable = false, length = 30)
    private EstadoSeguimiento estadoSeguimiento;

    @Column(name = "salio_de_atencion", nullable = false)
    private Boolean salioDeAtencion;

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
