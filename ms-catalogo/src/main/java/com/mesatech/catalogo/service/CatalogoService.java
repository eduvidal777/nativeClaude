package com.mesatech.catalogo.service;

import com.mesatech.catalogo.dto.CategoriaCreadaEvent;
import com.mesatech.catalogo.dto.CategoriaRequest;
import com.mesatech.catalogo.dto.PrioridadRenombradaEvent;
import com.mesatech.catalogo.dto.PrioridadRequest;
import com.mesatech.catalogo.messaging.CategoriaRabbitPublisher;
import com.mesatech.catalogo.messaging.PrioridadKafkaProducer;
import com.mesatech.catalogo.model.Categoria;
import com.mesatech.catalogo.model.Prioridad;
import com.mesatech.catalogo.repository.CategoriaRepository;
import com.mesatech.catalogo.repository.PrioridadRepository;
import org.springframework.amqp.AmqpException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CatalogoService {

    private final CategoriaRepository categoriaRepository;
    private final PrioridadRepository prioridadRepository;
    private final CategoriaRabbitPublisher categoriaRabbitPublisher;
    private final PrioridadKafkaProducer prioridadKafkaProducer;

    public CatalogoService(
            CategoriaRepository categoriaRepository,
            PrioridadRepository prioridadRepository,
            CategoriaRabbitPublisher categoriaRabbitPublisher,
            PrioridadKafkaProducer prioridadKafkaProducer
    ) {
        this.categoriaRepository = categoriaRepository;
        this.prioridadRepository = prioridadRepository;
        this.categoriaRabbitPublisher = categoriaRabbitPublisher;
        this.prioridadKafkaProducer = prioridadKafkaProducer;
    }

    @Transactional(readOnly = true)
    public List<Categoria> listarCategorias() {
        return categoriaRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Prioridad> listarPrioridades() {
        return prioridadRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> obtenerCatalogoCompleto() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("categorias", categoriaRepository.findAll());
        result.put("prioridades", prioridadRepository.findAll());
        return result;
    }

    public Map<String, Object> crearCategoriaYPublicar(CategoriaRequest request) {
        Categoria guardada = guardarCategoria(request);

        CategoriaCreadaEvent evento = CategoriaCreadaEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .tipoEvento("CATEGORIA_CREADA")
                .fechaEvento(Instant.now())
                .categoriaId(guardada.getId())
                .nombre(guardada.getNombre())
                .build();

        try {
            categoriaRabbitPublisher.publicarCategoriaCreada(evento);
        } catch (AmqpException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "La categoría (id=" + guardada.getId() + ") se guardó en RDS Catálogo, "
                            + "pero no se pudo confirmar su publicación en RabbitMQ (eventId=" + evento.getEventId() + "). "
                            + "El registro permanece persistido en RDS Catálogo.",
                    e
            );
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("categoria", guardada);
        response.put("eventId", evento.getEventId());
        response.put("eventoPublicado", true);
        return response;
    }

    @Transactional
    protected Categoria guardarCategoria(CategoriaRequest request) {
        Categoria categoria = new Categoria();
        categoria.setNombre(request.getNombre().trim());
        categoria.setDescripcion(request.getDescripcion());
        categoria.setActiva(request.getActiva() != null ? request.getActiva() : true);
        categoria.setFechaCreacion(Instant.now());
        return categoriaRepository.save(categoria);
    }

    @Transactional
    public Categoria actualizarCategoria(Long id, CategoriaRequest request) {
        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoría no encontrada"));
        categoria.setNombre(request.getNombre().trim());
        categoria.setDescripcion(request.getDescripcion());
        if (request.getActiva() != null) {
            categoria.setActiva(request.getActiva());
        }
        return categoriaRepository.save(categoria);
    }

    @Transactional
    public void eliminarCategoria(Long id) {
        if (!categoriaRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoría no encontrada");
        }
        categoriaRepository.deleteById(id);
    }

    @Transactional
    public Prioridad crearPrioridad(PrioridadRequest request) {
        Prioridad prioridad = new Prioridad();
        prioridad.setNombre(request.getNombre());
        prioridad.setNivel(request.getNivel());
        prioridad.setDescripcion(request.getDescripcion());
        prioridad.setActiva(request.getActiva() != null ? request.getActiva() : true);
        prioridad.setFechaActualizacion(Instant.now());
        return prioridadRepository.save(prioridad);
    }

    /**
     * Actualiza una prioridad. Si cambió el nombre (incluyendo diferencias de mayúsculas o espacios),
     * persiste el cambio en RDS Catálogo y publica el evento Kafka mesatech.prioridades.renombradas.
     */
    public Map<String, Object> actualizarPrioridadYPublicar(Long id, PrioridadRequest request) {
        Prioridad actual = prioridadRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Prioridad no encontrada"));

        String nombreAnterior = actual.getNombre();
        String nombreNuevo = request.getNombre();
        boolean cambioNombre = !nombreAnterior.equals(nombreNuevo);

        Prioridad actualizada = guardarActualizacionPrioridad(actual, request);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("prioridad", actualizada);
        response.put("cambioNombre", cambioNombre);

        if (cambioNombre) {
            PrioridadRenombradaEvent evento = PrioridadRenombradaEvent.builder()
                    .eventId(UUID.randomUUID().toString())
                    .tipoEvento("PRIORIDAD_RENOMBRADA")
                    .fechaEvento(Instant.now())
                    .prioridadId(actualizada.getId())
                    .nombreAnterior(nombreAnterior)
                    .nombreNuevo(nombreNuevo)
                    .nivel(actualizada.getNivel())
                    .build();

            var sendResult = prioridadKafkaProducer.publicarPrioridadRenombrada(evento);
            response.put("eventId", evento.getEventId());
            response.put("kafkaTopic", sendResult.getRecordMetadata().topic());
            response.put("kafkaPartition", sendResult.getRecordMetadata().partition());
            response.put("kafkaOffset", sendResult.getRecordMetadata().offset());
        }

        return response;
    }

    @Transactional
    protected Prioridad guardarActualizacionPrioridad(Prioridad prioridad, PrioridadRequest request) {
        prioridad.setNombre(request.getNombre());
        prioridad.setNivel(request.getNivel());
        prioridad.setDescripcion(request.getDescripcion());
        if (request.getActiva() != null) {
            prioridad.setActiva(request.getActiva());
        }
        prioridad.setFechaActualizacion(Instant.now());
        return prioridadRepository.save(prioridad);
    }

    @Transactional
    public void eliminarPrioridad(Long id) {
        if (!prioridadRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Prioridad no encontrada");
        }
        prioridadRepository.deleteById(id);
    }
}
