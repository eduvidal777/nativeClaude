package com.mesatech.bff.controller;

import com.mesatech.bff.service.DownstreamProxyService;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
public class BffController {

    private final DownstreamProxyService proxy;

    public BffController(DownstreamProxyService proxy) {
        this.proxy = proxy;
    }

    @GetMapping("/v1/me")
    public ResponseEntity<Map<String, Object>> me(Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        List<String> authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("oid", jwt.getClaimAsString("oid"));
        profile.put("sub", jwt.getSubject());
        profile.put("name", jwt.getClaimAsString("name"));
        profile.put("preferred_username", jwt.getClaimAsString("preferred_username"));
        profile.put("roles", jwt.getClaimAsStringList("roles"));
        profile.put("scp", jwt.getClaimAsString("scp"));
        profile.put("authorities", authorities);
        return ResponseEntity.ok(profile);
    }

    // === Rutas hacia MS1 Catálogo (EC2-3 por IP privada) ===

    @GetMapping("/v1/catalogo")
    public ResponseEntity<String> obtenerCatalogo() {
        return proxy.forwardToCatalogo(HttpMethod.GET, "/api/v1/catalogo", null);
    }

    @GetMapping("/v1/catalogo/categorias")
    public ResponseEntity<String> listarCategorias() {
        return proxy.forwardToCatalogo(HttpMethod.GET, "/api/v1/catalogo/categorias", null);
    }

    @PostMapping("/v1/catalogo/categorias")
    public ResponseEntity<String> crearCategoria(@RequestBody String body) {
        return proxy.forwardToCatalogo(HttpMethod.POST, "/api/v1/catalogo/categorias", body);
    }

    @PutMapping("/v1/catalogo/categorias/{id}")
    public ResponseEntity<String> actualizarCategoria(@PathVariable Long id, @RequestBody String body) {
        return proxy.forwardToCatalogo(HttpMethod.PUT, "/api/v1/catalogo/categorias/" + id, body);
    }

    @DeleteMapping("/v1/catalogo/categorias/{id}")
    public ResponseEntity<String> eliminarCategoria(@PathVariable Long id) {
        return proxy.forwardToCatalogo(HttpMethod.DELETE, "/api/v1/catalogo/categorias/" + id, null);
    }

    @GetMapping("/v1/catalogo/prioridades")
    public ResponseEntity<String> listarPrioridades() {
        return proxy.forwardToCatalogo(HttpMethod.GET, "/api/v1/catalogo/prioridades", null);
    }

    @PostMapping("/v1/catalogo/prioridades")
    public ResponseEntity<String> crearPrioridad(@RequestBody String body) {
        return proxy.forwardToCatalogo(HttpMethod.POST, "/api/v1/catalogo/prioridades", body);
    }

    @PutMapping("/v1/catalogo/prioridades/{id}")
    public ResponseEntity<String> actualizarPrioridad(@PathVariable Long id, @RequestBody String body) {
        return proxy.forwardToCatalogo(HttpMethod.PUT, "/api/v1/catalogo/prioridades/" + id, body);
    }

    @DeleteMapping("/v1/catalogo/prioridades/{id}")
    public ResponseEntity<String> eliminarPrioridad(@PathVariable Long id) {
        return proxy.forwardToCatalogo(HttpMethod.DELETE, "/api/v1/catalogo/prioridades/" + id, null);
    }

    @GetMapping("/v1/catalogo/auditoria-prioridades")
    public ResponseEntity<String> listarAuditoriaPrioridades(
            @RequestParam(required = false) String eventId,
            @RequestParam(required = false) Long prioridadId
    ) {
        String path = buildQuery("/api/v1/catalogo/auditoria-prioridades", eventId, "prioridadId", prioridadId);
        return proxy.forwardToCatalogo(HttpMethod.GET, path, null);
    }

    // === Rutas hacia MS2 Solicitudes (EC2-4 por IP privada) ===

    @PostMapping("/v1/solicitudes")
    public ResponseEntity<String> crearSolicitud(@RequestBody String body, Authentication auth) {
        return proxy.forwardToSolicitudes(HttpMethod.POST, "/api/v1/solicitudes", body, extractUserId(auth));
    }

    @GetMapping("/v1/solicitudes/mias")
    public ResponseEntity<String> listarMiasV1(Authentication auth) {
        return proxy.forwardToSolicitudes(HttpMethod.GET, "/api/v1/solicitudes/mias", null, extractUserId(auth));
    }

    @GetMapping("/v1/solicitudes")
    public ResponseEntity<String> listarTodasV1() {
        return proxy.forwardToSolicitudes(HttpMethod.GET, "/api/v1/solicitudes", null, null);
    }

    @GetMapping("/v2/solicitudes")
    public ResponseEntity<String> listarTodasV2() {
        return proxy.forwardToSolicitudes(HttpMethod.GET, "/api/v2/solicitudes", null, null);
    }

    @GetMapping("/v2/solicitudes/mias")
    public ResponseEntity<String> listarMiasV2(Authentication auth) {
        return proxy.forwardToSolicitudes(HttpMethod.GET, "/api/v2/solicitudes/mias", null, extractUserId(auth));
    }

    @RequestMapping(value = "/v1/solicitudes/{id}/estado", method = {RequestMethod.PATCH, RequestMethod.PUT})
    public ResponseEntity<String> cambiarEstado(@PathVariable Long id, @RequestBody String body) {
        return proxy.forwardToSolicitudes(HttpMethod.PATCH, "/api/v1/solicitudes/" + id + "/estado", body, null);
    }

    @GetMapping("/v1/solicitudes/categorias-locales")
    public ResponseEntity<String> listarCategoriasLocales() {
        return proxy.forwardToSolicitudes(HttpMethod.GET, "/api/v1/solicitudes/categorias-locales", null, null);
    }

    @GetMapping("/v1/solicitudes/seguimiento")
    public ResponseEntity<String> listarSeguimiento(
            @RequestParam(required = false) String eventId,
            @RequestParam(required = false) Long solicitudId
    ) {
        String path = buildQuery("/api/v1/solicitudes/seguimiento", eventId, "solicitudId", solicitudId);
        return proxy.forwardToSolicitudes(HttpMethod.GET, path, null, null);
    }

    @GetMapping("/v1/solicitudes/historial-estados")
    public ResponseEntity<String> listarHistorialEstados(
            @RequestParam(required = false) String eventId,
            @RequestParam(required = false) Long solicitudId
    ) {
        String path = buildQuery("/api/v1/solicitudes/historial-estados", eventId, "solicitudId", solicitudId);
        return proxy.forwardToSolicitudes(HttpMethod.GET, path, null, null);
    }

    private String extractUserId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            String oid = jwt.getClaimAsString("oid");
            if (oid != null && !oid.isBlank()) {
                return oid;
            }
            return jwt.getSubject();
        }
        return "anonymous";
    }

    private String buildQuery(String basePath, String eventId, String idParamName, Long idValue) {
        StringBuilder sb = new StringBuilder(basePath);
        boolean hasQuery = false;
        if (eventId != null && !eventId.isBlank()) {
            sb.append("?eventId=").append(eventId);
            hasQuery = true;
        }
        if (idValue != null) {
            sb.append(hasQuery ? "&" : "?").append(idParamName).append("=").append(idValue);
        }
        return sb.toString();
    }
}
