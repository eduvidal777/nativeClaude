package com.mesatech.solicitudes.repository;

import com.mesatech.solicitudes.model.SeguimientoSolicitud;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SeguimientoSolicitudRepository extends JpaRepository<SeguimientoSolicitud, Long> {
    List<SeguimientoSolicitud> findByEventId(String eventId);
    List<SeguimientoSolicitud> findBySolicitudIdOrderByFechaProcesamientoDesc(Long solicitudId);
    List<SeguimientoSolicitud> findAllByOrderByFechaProcesamientoDesc();
}
