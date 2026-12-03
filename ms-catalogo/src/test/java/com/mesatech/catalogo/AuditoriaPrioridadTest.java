package com.mesatech.catalogo;

import com.mesatech.catalogo.dto.PrioridadRenombradaEvent;
import com.mesatech.catalogo.logging.OperationalLogService;
import com.mesatech.catalogo.messaging.PrioridadKafkaProducer;
import com.mesatech.catalogo.messaging.PrioridadRenombradaListener;
import com.mesatech.catalogo.model.AuditoriaCambioPrioridad;
import com.mesatech.catalogo.model.ClasificacionCambioPrioridad;
import com.mesatech.catalogo.repository.AuditoriaCambioPrioridadRepository;
import com.mesatech.catalogo.service.AuditoriaPrioridadService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuditoriaPrioridadTest {

    private AuditoriaCambioPrioridadRepository repository;
    private AuditoriaPrioridadService service;
    private PrioridadKafkaProducer producer;
    private OperationalLogService logService;
    private PrioridadRenombradaListener listener;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(AuditoriaCambioPrioridadRepository.class);
        when(repository.save(any())).thenAnswer(inv -> {
            AuditoriaCambioPrioridad a = inv.getArgument(0);
            a.setId(1L);
            return a;
        });
        service = new AuditoriaPrioridadService(repository);
        producer = Mockito.mock(PrioridadKafkaProducer.class);
        logService = Mockito.mock(OperationalLogService.class);
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        listener = new PrioridadRenombradaListener(validator, service, producer, logService);
    }

    @Test
    void clasificaCorreccionDeFormatoCuandoSoloCambianMayusculasOEspacios() {
        assertThat(service.clasificarCambio("ALTA", "  alta  "))
                .isEqualTo(ClasificacionCambioPrioridad.CORRECCION_FORMATO);
        assertThat(service.clasificarCambio("Muy Alta", "muy   alta"))
                .isEqualTo(ClasificacionCambioPrioridad.CORRECCION_FORMATO);
    }

    @Test
    void clasificaRequiereRevisionCuandoCambiaElTextoReal() {
        assertThat(service.clasificarCambio("ALTA", "CRITICA"))
                .isEqualTo(ClasificacionCambioPrioridad.REQUIERE_REVISION_CATALOGO);
    }

    @Test
    void listenerRechazaEventoInvalidoYProcesaSiguienteValidoConMismaKey() {
        PrioridadRenombradaEvent invalido = PrioridadRenombradaEvent.builder()
                .eventId("evt-prio-invalid-001")
                .tipoEvento("PRIORIDAD_RENOMBRADA")
                .fechaEvento(Instant.now())
                .prioridadId(-5L)
                .nombreAnterior("ALTA")
                .nombreNuevo("CRITICA$$$")
                .nivel(99)
                .build();

        PrioridadRenombradaEvent valido = PrioridadRenombradaEvent.builder()
                .eventId("evt-prio-valid-002")
                .tipoEvento("PRIORIDAD_RENOMBRADA")
                .fechaEvento(Instant.now())
                .prioridadId(1L)
                .nombreAnterior("ALTA")
                .nombreNuevo("CRITICA")
                .nivel(1)
                .build();

        listener.consumirPrioridadRenombrada(new ConsumerRecord<>("mesatech.prioridades.renombradas", 0, 10L, "1", invalido));
        verify(repository, never()).save(any());
        verify(producer, times(1)).publicarEventoRechazado(any());

        listener.consumirPrioridadRenombrada(new ConsumerRecord<>("mesatech.prioridades.renombradas", 0, 11L, "1", valido));
        verify(repository, times(1)).save(any());
    }
}
