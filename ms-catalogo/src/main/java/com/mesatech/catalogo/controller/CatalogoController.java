package com.mesatech.catalogo.controller;

import com.mesatech.catalogo.dto.CategoriaRequest;
import com.mesatech.catalogo.dto.PrioridadRequest;
import com.mesatech.catalogo.model.AuditoriaCambioPrioridad;
import com.mesatech.catalogo.model.Categoria;
import com.mesatech.catalogo.model.Prioridad;
import com.mesatech.catalogo.service.AuditoriaPrioridadService;
import com.mesatech.catalogo.service.CatalogoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/catalogo")
public class CatalogoController {

    private final CatalogoService catalogoService;
    private final AuditoriaPrioridadService auditoriaPrioridadService;

    public CatalogoController(
            CatalogoService catalogoService,
            AuditoriaPrioridadService auditoriaPrioridadService
    ) {
        this.catalogoService = catalogoService;
        this.auditoriaPrioridadService = auditoriaPrioridadService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> obtenerCatalogo() {
        return ResponseEntity.ok(catalogoService.obtenerCatalogoCompleto());
    }

    @GetMapping("/categorias")
    public ResponseEntity<List<Categoria>> listarCategorias() {
        return ResponseEntity.ok(catalogoService.listarCategorias());
    }

    @PostMapping("/categorias")
    public ResponseEntity<Map<String, Object>> crearCategoria(@Valid @RequestBody CategoriaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogoService.crearCategoriaYPublicar(request));
    }

    @PutMapping("/categorias/{id}")
    public ResponseEntity<Categoria> actualizarCategoria(
            @PathVariable Long id,
            @Valid @RequestBody CategoriaRequest request
    ) {
        return ResponseEntity.ok(catalogoService.actualizarCategoria(id, request));
    }

    @DeleteMapping("/categorias/{id}")
    public ResponseEntity<Void> eliminarCategoria(@PathVariable Long id) {
        catalogoService.eliminarCategoria(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/prioridades")
    public ResponseEntity<List<Prioridad>> listarPrioridades() {
        return ResponseEntity.ok(catalogoService.listarPrioridades());
    }

    @PostMapping("/prioridades")
    public ResponseEntity<Prioridad> crearPrioridad(@Valid @RequestBody PrioridadRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogoService.crearPrioridad(request));
    }

    @PutMapping("/prioridades/{id}")
    public ResponseEntity<Map<String, Object>> actualizarPrioridad(
            @PathVariable Long id,
            @Valid @RequestBody PrioridadRequest request
    ) {
        return ResponseEntity.ok(catalogoService.actualizarPrioridadYPublicar(id, request));
    }

    @DeleteMapping("/prioridades/{id}")
    public ResponseEntity<Void> eliminarPrioridad(@PathVariable Long id) {
        catalogoService.eliminarPrioridad(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/auditoria-prioridades")
    public ResponseEntity<List<AuditoriaCambioPrioridad>> listarAuditorias(
            @RequestParam(required = false) String eventId,
            @RequestParam(required = false) Long prioridadId
    ) {
        return ResponseEntity.ok(auditoriaPrioridadService.listarAuditorias(eventId, prioridadId));
    }
}
