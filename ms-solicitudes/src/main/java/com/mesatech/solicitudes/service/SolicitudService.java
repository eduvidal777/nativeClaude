package com.mesatech.solicitudes.service;

import com.mesatech.solicitudes.dto.*;
import com.mesatech.solicitudes.messaging.SolicitudesKafkaProducer;
import com.mesatech.solicitudes.model.CategoriaLocal;
import com.mesatech.solicitudes.model.EstadoSolicitud;
import com.mesatech.solicitudes.model.Solicitud;
import com.mesatech.solicitudes.repository.CategoriaLocalRepository;
import com.mesatech.solicitudes.repository.SolicitudRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SolicitudService {

    private final SolicitudRepository solicitudRepository;
    private final CategoriaLocalRepository categoriaLocalRepository;
    private final SolicitudesKafkaProducer kafkaProducer;

    public SolicitudService(
            SolicitudRepository solicitudRepository,
            CategoriaLocalRepository categoriaLocalRepository,
            SolicitudesKafkaProducer kafkaProducer
    ) {
        this.solicitudRepository = solicitudRepository;
        this.categoriaLocalRepository = categoriaLocalRepository;
        this.kafkaProducer = kafkaProducer;
    }

    public Map<String, Object> crearSolicitudYPublicar(CrearSolicitudRequest request, String usuarioSolicitante) {
        CategoriaLocal categoriaLocal = categoriaLocalRepository.findById(request.getCategoriaId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "La categoría " + request.getCategoriaId()
                                + " no existe aún en la copia local de RDS Solicitudes (verificar sincronización RabbitMQ)"
                ));

        Instant ahora = Instant.now();
        Solicitud nueva = Solicitud.builder()
                .titulo(request.getTitulo().trim())
                .descripcion(request.getDescripcion().trim())
                .categoriaId(categoriaLocal.getCategoriaId())
                .categoriaNombre(categoriaLocal.getNombre())
                .prioridad(request.getPrioridad().trim().toUpperCase(Locale.ROOT))
                .usuarioSolicitante(usuarioSolicitante)
                .estado(EstadoSolicitud.CREADA)
                .fechaCreacion(ahora)
                .fechaActualizacion(ahora)
                .build();

        Solicitud guardada = solicitudRepository.save(nueva);

        SolicitudCreadaEvent evento = SolicitudCreadaEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .tipoEvento("SOLICITUD_CREADA")
                .fechaEvento(ahora)
                .solicitudId(guardada.getId())
                .categoriaId(guardada.getCategoriaId())
                .prioridad(guardada.getPrioridad())
                .estadoInicial(EstadoSolicitud.CREADA.name())
                .build();

        var sendResult = kafkaProducer.publicarSolicitudCreada(evento);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("solicitud", guardada);
        response.put("eventId", evento.getEventId());
        response.put("kafkaTopic", sendResult.getRecordMetadata().topic());
        response.put("kafkaPartition", sendResult.getRecordMetadata().partition());
        response.put("kafkaOffset", sendResult.getRecordMetadata().offset());
        return response;
    }

    public Map<String, Object> cambiarEstadoYPublicar(Long id, CambiarEstadoRequest request) {
        Solicitud solicitud = solicitudRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitud no encontrada"));

        EstadoSolicitud estadoAnterior = solicitud.getEstado();
        EstadoSolicitud estadoNuevo = request.getEstadoNuevo();

        validarTransicionEstado(estadoAnterior, estadoNuevo);

        solicitud.setEstado(estadoNuevo);
        if (request.getNotaAtencion() != null && !request.getNotaAtencion().isBlank()) {
            solicitud.setNotaAtencion(request.getNotaAtencion().trim());
        }
        solicitud.setFechaActualizacion(Instant.now());

        Solicitud actualizada = solicitudRepository.save(solicitud);

        SolicitudEstadoCambiadoEvent evento = SolicitudEstadoCambiadoEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .tipoEvento("SOLICITUD_ESTADO_CAMBIADO")
                .fechaEvento(actualizada.getFechaActualizacion())
                .solicitudId(actualizada.getId())
                .estadoAnterior(estadoAnterior.name())
                .estadoNuevo(estadoNuevo.name())
                .build();

        var sendResult = kafkaProducer.publicarEstadoCambiado(evento);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("solicitud", actualizada);
        response.put("eventId", evento.getEventId());
        response.put("kafkaTopic", sendResult.getRecordMetadata().topic());
        response.put("kafkaPartition", sendResult.getRecordMetadata().partition());
        response.put("kafkaOffset", sendResult.getRecordMetadata().offset());
        return response;
    }

    /**
     * Regla de negocio EP1/EP2/EP3:
     * Flujo: CREADA -> ASIGNADA -> EN_PROCESO -> RESUELTA -> CERRADA (o CANCELADA).
     * Una solicitud NO puede pasar a RESUELTA si antes no se encuentra en EN_PROCESO.
     */
    public void validarTransicionEstado(EstadoSolicitud actual, EstadoSolicitud nuevo) {
        if (actual == nuevo) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La solicitud ya se encuentra en estado " + actual
            );
        }
        if (actual == EstadoSolicitud.CERRADA || actual == EstadoSolicitud.CANCELADA) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "No se puede modificar una solicitud en estado final " + actual
            );
        }
        if (nuevo == EstadoSolicitud.RESUELTA && actual != EstadoSolicitud.EN_PROCESO) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Regla de negocio violada: una solicitud no puede pasar a RESUELTA si no está en EN_PROCESO (estado actual: " + actual + ")"
            );
        }
        if (nuevo == EstadoSolicitud.CERRADA && actual != EstadoSolicitud.RESUELTA) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Una solicitud solo puede pasar a CERRADA desde RESUELTA (estado actual: " + actual + ")"
            );
        }
    }

    @Transactional(readOnly = true)
    public List<Solicitud> listarTodas() {
        return solicitudRepository.findAllByOrderByFechaCreacionDesc();
    }

    @Transactional(readOnly = true)
    public List<Solicitud> listarMias(String usuarioSolicitante) {
        return solicitudRepository.findByUsuarioSolicitanteOrderByFechaCreacionDesc(usuarioSolicitante);
    }

    @Transactional(readOnly = true)
    public SolicitudesV2Response construirRespuestaV2(List<Solicitud> solicitudes) {
        Map<String, Long> resumen = solicitudes.stream()
                .collect(Collectors.groupingBy(s -> s.getEstado().name(), LinkedHashMap::new, Collectors.counting()));

        long preferentes = solicitudes.stream()
                .filter(s -> "ALTA".equalsIgnoreCase(s.getPrioridad()))
                .count();

        return SolicitudesV2Response.builder()
                .apiVersion("v2")
                .generatedAtUtc(Instant.now())
                .total(solicitudes.size())
                .atencionPreferenteCount(preferentes)
                .resumenPorEstado(resumen)
                .solicitudes(solicitudes)
                .build();
    }
}
