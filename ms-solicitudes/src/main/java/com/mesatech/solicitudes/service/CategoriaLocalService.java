package com.mesatech.solicitudes.service;

import com.mesatech.solicitudes.dto.CategoriaCreadaMensaje;
import com.mesatech.solicitudes.model.CategoriaLocal;
import com.mesatech.solicitudes.repository.CategoriaLocalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class CategoriaLocalService {

    private final CategoriaLocalRepository repository;

    public CategoriaLocalService(CategoriaLocalRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public CategoriaLocal guardarCopiaLocal(CategoriaCreadaMensaje mensaje) {
        CategoriaLocal local = CategoriaLocal.builder()
                .categoriaId(mensaje.getCategoriaId())
                .nombre(mensaje.getNombre())
                .eventIdOrigen(mensaje.getEventId())
                .fechaEventoOrigen(mensaje.getFechaEvento() != null ? mensaje.getFechaEvento() : Instant.now())
                .fechaSincronizacion(Instant.now())
                .build();
        return repository.save(local);
    }

    @Transactional(readOnly = true)
    public List<CategoriaLocal> listarCategoriasLocales() {
        return repository.findAllByOrderByNombreAsc();
    }
}
