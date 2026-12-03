package com.mesatech.solicitudes.repository;

import com.mesatech.solicitudes.model.HistorialEstadoSolicitud;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HistorialEstadoSolicitudRepository extends JpaRepository<HistorialEstadoSolicitud, Long> {
    List<HistorialEstadoSolicitud> findByEventId(String eventId);
    List<HistorialEstadoSolicitud> findBySolicitudIdOrderByFechaProcesamientoDesc(Long solicitudId);
    List<HistorialEstadoSolicitud> findAllByOrderByFechaProcesamientoDesc();
}
