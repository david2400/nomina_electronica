package com.essenza.nomina_electronica.solicitud.aplicacion;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.essenza.nomina_electronica.solicitud.SolicitudesEnCurso;
import com.essenza.nomina_electronica.solicitud.dominio.EmpleadoSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.NuevaSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.Solicitud;
import com.essenza.nomina_electronica.solicitud.infraestructura.SolicitudRepositorio;

/** Crear y consultar solicitudes. Lo usa la API que llama PHP. */
@Service
public class ServicioSolicitudes implements SolicitudesEnCurso {

    private static final Logger log = LoggerFactory.getLogger(ServicioSolicitudes.class);

    private final SolicitudRepositorio repositorio;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;

    public ServicioSolicitudes(SolicitudRepositorio repositorio, ApplicationEventPublisher eventos, Clock reloj) {
        this.repositorio = repositorio;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    /**
     * Guarda la solicitud y responde de inmediato. El proceso arranca en segundo plano
     * cuando la transacción confirma.
     *
     * @throws SolicitudActivaException si ya hay una solicitud pendiente o en proceso
     */
    @Transactional
    public Solicitud crear(NuevaSolicitud nueva) {
        repositorio.bloquearCreacion();
        Optional<Solicitud> activa = repositorio.activa();
        if (activa.isPresent()) {
            throw new SolicitudActivaException(activa.get());
        }

        long id;
        try {
            id = repositorio.insertar(nueva, LocalDateTime.now(reloj));
        } catch (DuplicateKeyException carrera) {
            // Otra petición creó una solicitud entre la consulta y el INSERT; el índice único la frenó.
            throw new SolicitudActivaException(repositorio.activa().orElse(null));
        }
        log.info("Solicitud {} creada: {} {}-{} con {} empleados, por {}", id, nueva.tipo(), nueva.anio(),
                nueva.mes(), nueva.empleados().size(), nueva.solicitante());
        eventos.publishEvent(new SolicitudRegistrada(id));
        return repositorio.buscar(id).orElseThrow();
    }

    public Solicitud consultar(long id) {
        return repositorio.buscar(id).orElseThrow(() -> new SolicitudNoEncontradaException(id));
    }

    public Optional<Solicitud> activa() {
        return repositorio.activa();
    }

    @Override
    public boolean hayActiva() {
        return repositorio.activa().isPresent();
    }

    public List<Solicitud> recientes(int limite) {
        return repositorio.recientes(Math.max(1, Math.min(limite, 100)));
    }

    /**
     * Resultado por empleado. Vacío mientras la solicitud esté activa: los resultados solo
     * se muestran cuando todo terminó.
     */
    public Optional<List<EmpleadoSolicitud>> resultadoEmpleados(Solicitud solicitud) {
        if (solicitud.estado().activa()) {
            return Optional.empty();
        }
        return Optional.of(repositorio.empleados(solicitud.id()));
    }
}
