package com.mesatech.catalogo.repository;

import com.mesatech.catalogo.model.AuditoriaCambioPrioridad;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditoriaCambioPrioridadRepository extends JpaRepository<AuditoriaCambioPrioridad, Long> {
    List<AuditoriaCambioPrioridad> findByEventId(String eventId);
    List<AuditoriaCambioPrioridad> findByPrioridadIdOrderByFechaProcesamientoDesc(Long prioridadId);
    List<AuditoriaCambioPrioridad> findAllByOrderByFechaProcesamientoDesc();
}
