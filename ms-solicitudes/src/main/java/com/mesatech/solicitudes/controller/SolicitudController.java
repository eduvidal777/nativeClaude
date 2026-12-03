package com.mesatech.solicitudes.controller;

import com.mesatech.solicitudes.dto.CambiarEstadoRequest;
import com.mesatech.solicitudes.dto.CrearSolicitudRequest;
import com.mesatech.solicitudes.dto.SolicitudesV2Response;
import com.mesatech.solicitudes.model.CategoriaLocal;
import com.mesatech.solicitudes.model.HistorialEstadoSolicitud;
import com.mesatech.solicitudes.model.SeguimientoSolicitud;
import com.mesatech.solicitudes.model.Solicitud;
import com.mesatech.solicitudes.service.CategoriaLocalService;
import com.mesatech.solicitudes.service.HistorialEstadoService;
import com.mesatech.solicitudes.service.SeguimientoSolicitudService;
import com.mesatech.solicitudes.service.SolicitudService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class SolicitudController {

    private final SolicitudService solicitudService;
    private final CategoriaLocalService categoriaLocalService;
    private final SeguimientoSolicitudService seguimientoService;
    private final HistorialEstadoService historialEstadoService;

    public SolicitudController(
            SolicitudService solicitudService,
            CategoriaLocalService categoriaLocalService,
            SeguimientoSolicitudService seguimientoService,
            HistorialEstadoService historialEstadoService
    ) {
        this.solicitudService = solicitudService;
        this.categoriaLocalService = categoriaLocalService;
        this.seguimientoService = seguimientoService;
        this.historialEstadoService = historialEstadoService;
    }

    // === v1 Endpoints ===

    @PostMapping("/api/v1/solicitudes")
    public ResponseEntity<Map<String, Object>> crearSolicitud(
            @Valid @RequestBody CrearSolicitudRequest request,
            @RequestHeader(value = "X-User-Id", defaultValue = "anonymous") String userId
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(solicitudService.crearSolicitudYPublicar(request, userId));
    }

    @GetMapping("/api/v1/solicitudes/mias")
    public ResponseEntity<List<Solicitud>> listarMiasV1(
            @RequestHeader(value = "X-User-Id", defaultValue = "anonymous") String userId
    ) {
        return ResponseEntity.ok(solicitudService.listarMias(userId));
    }

    @GetMapping("/api/v1/solicitudes")
    public ResponseEntity<List<Solicitud>> listarTodasV1() {
        return ResponseEntity.ok(solicitudService.listarTodas());
    }

    @RequestMapping(value = "/api/v1/solicitudes/{id}/estado", method = {RequestMethod.PATCH, RequestMethod.PUT})
    public ResponseEntity<Map<String, Object>> cambiarEstado(
            @PathVariable Long id,
            @Valid @RequestBody CambiarEstadoRequest request
    ) {
        return ResponseEntity.ok(solicitudService.cambiarEstadoYPublicar(id, request));
    }

    @GetMapping("/api/v1/solicitudes/categorias-locales")
    public ResponseEntity<List<CategoriaLocal>> listarCategoriasLocales() {
        return ResponseEntity.ok(categoriaLocalService.listarCategoriasLocales());
    }

    @GetMapping("/api/v1/solicitudes/seguimiento")
    public ResponseEntity<List<SeguimientoSolicitud>> listarSeguimiento(
            @RequestParam(required = false) String eventId,
            @RequestParam(required = false) Long solicitudId
    ) {
        return ResponseEntity.ok(seguimientoService.listarSeguimientos(eventId, solicitudId));
    }

    @GetMapping("/api/v1/solicitudes/historial-estados")
    public ResponseEntity<List<HistorialEstadoSolicitud>> listarHistorialEstados(
            @RequestParam(required = false) String eventId,
            @RequestParam(required = false) Long solicitudId
    ) {
        return ResponseEntity.ok(historialEstadoService.listarHistorial(eventId, solicitudId));
    }

    // === v2 Endpoints (coexisten con v1 sin romper contratos anteriores) ===

    @GetMapping("/api/v2/solicitudes")
    public ResponseEntity<SolicitudesV2Response> listarTodasV2() {
        return ResponseEntity.ok(solicitudService.construirRespuestaV2(solicitudService.listarTodas()));
    }

    @GetMapping("/api/v2/solicitudes/mias")
    public ResponseEntity<SolicitudesV2Response> listarMiasV2(
            @RequestHeader(value = "X-User-Id", defaultValue = "anonymous") String userId
    ) {
        return ResponseEntity.ok(solicitudService.construirRespuestaV2(solicitudService.listarMias(userId)));
    }
}
