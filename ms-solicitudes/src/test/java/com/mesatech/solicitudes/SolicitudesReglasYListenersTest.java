package com.mesatech.solicitudes;

import com.mesatech.solicitudes.dto.SolicitudCreadaEvent;
import com.mesatech.solicitudes.dto.SolicitudEstadoCambiadoEvent;
import com.mesatech.solicitudes.logging.OperationalLogService;
import com.mesatech.solicitudes.messaging.SolicitudCreadaListener;
import com.mesatech.solicitudes.messaging.SolicitudEstadoListener;
import com.mesatech.solicitudes.messaging.SolicitudesKafkaProducer;
import com.mesatech.solicitudes.model.*;
import com.mesatech.solicitudes.repository.CategoriaLocalRepository;
import com.mesatech.solicitudes.repository.HistorialEstadoSolicitudRepository;
import com.mesatech.solicitudes.repository.SeguimientoSolicitudRepository;
import com.mesatech.solicitudes.repository.SolicitudRepository;
import com.mesatech.solicitudes.service.HistorialEstadoService;
import com.mesatech.solicitudes.service.SeguimientoSolicitudService;
import com.mesatech.solicitudes.service.SolicitudService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SolicitudesReglasYListenersTest {

    private SeguimientoSolicitudRepository seguimientoRepo;
    private HistorialEstadoSolicitudRepository historialRepo;
    private SolicitudesKafkaProducer producer;
    private OperationalLogService logService;
    private SeguimientoSolicitudService seguimientoService;
    private HistorialEstadoService historialService;
    private SolicitudCreadaListener creadaListener;
    private SolicitudEstadoListener estadoListener;
    private SolicitudService solicitudService;

    @BeforeEach
    void setUp() {
        seguimientoRepo = Mockito.mock(SeguimientoSolicitudRepository.class);
        when(seguimientoRepo.save(any())).thenAnswer(inv -> {
            SeguimientoSolicitud s = inv.getArgument(0);
            s.setId(10L);
            return s;
        });
        historialRepo = Mockito.mock(HistorialEstadoSolicitudRepository.class);
        when(historialRepo.save(any())).thenAnswer(inv -> {
            HistorialEstadoSolicitud h = inv.getArgument(0);
            h.setId(20L);
            return h;
        });
        producer = Mockito.mock(SolicitudesKafkaProducer.class);
        logService = Mockito.mock(OperationalLogService.class);
        seguimientoService = new SeguimientoSolicitudService(seguimientoRepo);
        historialService = new HistorialEstadoService(historialRepo);

        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        creadaListener = new SolicitudCreadaListener(validator, seguimientoService, producer, logService);
        estadoListener = new SolicitudEstadoListener(validator, historialService, producer, logService);

        solicitudService = new SolicitudService(
                Mockito.mock(SolicitudRepository.class),
                Mockito.mock(CategoriaLocalRepository.class),
                producer
        );
    }

    @Test
    void clasificaPrioridadAltaComoPreferenteYRestoComoNormal() {
        assertThat(seguimientoService.clasificarPrioridad("ALTA")).isEqualTo(TipoAtencion.ATENCION_PREFERENTE);
        assertThat(seguimientoService.clasificarPrioridad("MEDIA")).isEqualTo(TipoAtencion.ATENCION_NORMAL);
        assertThat(seguimientoService.clasificarPrioridad("BAJA")).isEqualTo(TipoAtencion.ATENCION_NORMAL);
    }

    @Test
    void clasificaResueltaYCerradaComoSalioDeAtencionYRestoEnSeguimiento() {
        assertThat(historialService.evaluarEstadoSeguimiento("RESUELTA")).isEqualTo(EstadoSeguimiento.SALIO_DE_ATENCION);
        assertThat(historialService.evaluarEstadoSeguimiento("CERRADA")).isEqualTo(EstadoSeguimiento.SALIO_DE_ATENCION);
        assertThat(historialService.evaluarEstadoSeguimiento("ASIGNADA")).isEqualTo(EstadoSeguimiento.EN_SEGUIMIENTO);
        assertThat(historialService.evaluarEstadoSeguimiento("EN_PROCESO")).isEqualTo(EstadoSeguimiento.EN_SEGUIMIENTO);
    }

    @Test
    void impidePasarAResueltaSinEstarEnProceso() {
        assertThatThrownBy(() -> solicitudService.validarTransicionEstado(EstadoSolicitud.CREADA, EstadoSolicitud.RESUELTA))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("EN_PROCESO");
    }

    @Test
    void listenerSolicitudCreadaRechazaInvalidoYProcesaSiguienteValidoConMismaKey() {
        SolicitudCreadaEvent invalido = SolicitudCreadaEvent.builder()
                .eventId("evt-sol-inv-001")
                .tipoEvento("SOLICITUD_CREADA")
                .fechaEvento(Instant.now())
                .solicitudId(500L)
                .categoriaId(1L)
                .prioridad("SUPER_INVALIDA")
                .estadoInicial("CREADA")
                .build();

        SolicitudCreadaEvent valido = SolicitudCreadaEvent.builder()
                .eventId("evt-sol-val-002")
                .tipoEvento("SOLICITUD_CREADA")
                .fechaEvento(Instant.now())
                .solicitudId(500L)
                .categoriaId(1L)
                .prioridad("ALTA")
                .estadoInicial("CREADA")
                .build();

        creadaListener.consumirSolicitudCreada(new ConsumerRecord<>("mesatech.solicitudes.creadas", 1, 0L, "500", invalido));
        verify(seguimientoRepo, never()).save(any());
        verify(producer, times(1)).publicarEventoRechazado(any());

        creadaListener.consumirSolicitudCreada(new ConsumerRecord<>("mesatech.solicitudes.creadas", 1, 1L, "500", valido));
        verify(seguimientoRepo, times(1)).save(any());
    }

    @Test
    void listenerEstadoRechazaTransicionInvalidaYProcesaSiguienteValidoConMismaKey() {
        SolicitudEstadoCambiadoEvent invalido = SolicitudEstadoCambiadoEvent.builder()
                .eventId("evt-est-inv-001")
                .tipoEvento("SOLICITUD_ESTADO_CAMBIADO")
                .fechaEvento(Instant.now())
                .solicitudId(500L)
                .estadoAnterior("CREADA")
                .estadoNuevo("RESUELTA")
                .build();

        SolicitudEstadoCambiadoEvent valido = SolicitudEstadoCambiadoEvent.builder()
                .eventId("evt-est-val-002")
                .tipoEvento("SOLICITUD_ESTADO_CAMBIADO")
                .fechaEvento(Instant.now())
                .solicitudId(500L)
                .estadoAnterior("EN_PROCESO")
                .estadoNuevo("RESUELTA")
                .build();

        estadoListener.consumirEstadoCambiado(new ConsumerRecord<>("mesatech.solicitudes.estado-cambiado", 1, 5L, "500", invalido));
        verify(historialRepo, never()).save(any());
        verify(producer, times(1)).publicarEventoRechazado(any());

        estadoListener.consumirEstadoCambiado(new ConsumerRecord<>("mesatech.solicitudes.estado-cambiado", 1, 6L, "500", valido));
        verify(historialRepo, times(1)).save(any());
    }
}
