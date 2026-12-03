package com.mesatech.catalogo.repository;

import com.mesatech.catalogo.model.Prioridad;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PrioridadRepository extends JpaRepository<Prioridad, Long> {
    Optional<Prioridad> findByNombreIgnoreCase(String nombre);
}
