package com.essenza.nomina_electronica.solicitud.aplicacion;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.essenza.nomina_electronica.solicitud.ProcesadorSolicitud;
import com.essenza.nomina_electronica.solicitud.SolicitudEnProceso;
import com.essenza.nomina_electronica.solicitud.dominio.EmpleadoSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.Solicitud;
import com.essenza.nomina_electronica.solicitud.infraestructura.SolicitudRepositorio;

/**
 * Corre las solicitudes fuera de la petición web, de a una.
 * <ul>
 *   <li>Arranca apenas se confirma una solicitud nueva, sin esperar a la revisión periódica.</li>
 *   <li>Cada {@code app.solicitudes.revision} revisa si quedó alguna pendiente o interrumpida.</li>
 *   <li>Al iniciar el servicio retoma la que haya quedado en proceso, solo con los empleados que faltaban.</li>
 * </ul>
 */
@Component
class EjecutorSolicitudes {

    private static final Logger log = LoggerFactory.getLogger(EjecutorSolicitudes.class);

    private final SolicitudRepositorio repositorio;
    private final ServicioAvance avance;
    private final ObjectProvider<ProcesadorSolicitud> procesador;
    private final TaskExecutor ejecutor;
    private final PropiedadesSolicitudes propiedades;
    private final Clock reloj;
    private final AtomicBoolean ocupado = new AtomicBoolean(false);
    private final AtomicBoolean avisoSinProcesador = new AtomicBoolean(false);

    EjecutorSolicitudes(SolicitudRepositorio repositorio, ServicioAvance avance,
            ObjectProvider<ProcesadorSolicitud> procesador,
            @Qualifier(ConfiguracionSolicitudes.EJECUTOR) TaskExecutor ejecutor,
            PropiedadesSolicitudes propiedades, Clock reloj) {
        this.repositorio = repositorio;
        this.avance = avance;
        this.procesador = procesador;
        this.ejecutor = ejecutor;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @TransactionalEventListener
    void alRegistrar(SolicitudRegistrada evento) {
        programar();
    }

    @EventListener(ApplicationReadyEvent.class)
    void alIniciar() {
        programar();
    }

    @Scheduled(fixedDelayString = "${app.solicitudes.revision:PT30S}",
            initialDelayString = "${app.solicitudes.revision:PT30S}")
    void revisar() {
        programar();
    }

    /** Programa una ejecución en el hilo de solicitudes. Si ya hay una corriendo, no hace nada. */
    void programar() {
        if (ocupado.get()) {
            return;
        }
        try {
            ejecutor.execute(this::ejecutar);
        } catch (RejectedExecutionException llena) {
            // Ya hay ejecuciones en cola; alguna de ellas tomará la solicitud.
        }
    }

    /** Procesa solicitudes mientras haya alguna por tomar. */
    void ejecutar() {
        if (!ocupado.compareAndSet(false, true)) {
            return;
        }
        try {
            ProcesadorSolicitud p = procesador.getIfAvailable();
            if (p == null) {
                if (avisoSinProcesador.compareAndSet(false, true)) {
                    log.warn("No hay procesador de solicitudes configurado: las solicitudes quedan PENDIENTE.");
                }
                return;
            }
            Optional<SolicitudEnProceso> siguiente;
            while ((siguiente = tomarSiguiente()).isPresent()) {
                correr(p, siguiente.get());
            }
        } finally {
            ocupado.set(false);
        }
    }

    private Optional<SolicitudEnProceso> tomarSiguiente() {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        Optional<Long> id = repositorio.tomarPendiente(ahora);
        boolean retomada = false;
        if (id.isEmpty()) {
            id = repositorio.tomarInterrumpida(ahora, ahora.minus(propiedades.umbralInterrupcion()));
            retomada = id.isPresent();
        }
        if (id.isEmpty()) {
            return Optional.empty();
        }
        Solicitud s = repositorio.buscar(id.get()).orElseThrow();
        List<String> todos = repositorio.empleados(s.id()).stream().map(EmpleadoSolicitud::empleado).toList();
        return Optional.of(new SolicitudEnProceso(s.id(), s.anio(), s.mes(), s.tipo(), todos,
                repositorio.empleadosPendientes(s.id()), !todos.isEmpty(), retomada));
    }

    private void correr(ProcesadorSolicitud p, SolicitudEnProceso solicitud) {
        log.info("{} solicitud {} ({} empleados pendientes)", solicitud.retomada() ? "Retomando" : "Iniciando",
                solicitud.id(), solicitud.empleadosPendientes().size());
        try {
            p.procesar(solicitud, avance);
            avance.terminar(solicitud.id());
            log.info("Solicitud {} terminada", solicitud.id());
        } catch (RuntimeException error) {
            log.error("La solicitud {} falló", solicitud.id(), error);
            String mensaje = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
            avance.fallar(solicitud.id(), mensaje);
        }
    }
}
