package com.mesatech.catalogo.config;

import com.mesatech.catalogo.model.Prioridad;
import com.mesatech.catalogo.repository.PrioridadRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.List;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner seedPrioridades(PrioridadRepository prioridadRepository) {
        return args -> {
            if (prioridadRepository.count() == 0) {
                prioridadRepository.saveAll(List.of(
                        new Prioridad(null, "ALTA", 1, "Atención preferente de incidencias críticas", true, Instant.now()),
                        new Prioridad(null, "MEDIA", 2, "Atención estándar para incidencias operativas", true, Instant.now()),
                        new Prioridad(null, "BAJA", 3, "Consultas o requerimientos no urgentes", true, Instant.now())
                ));
            }
        };
    }
}
