package com.essenza.nomina_electronica.orquestacion.aplicacion;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import com.essenza.nomina_electronica.envio.ConectorDispapeles;
import com.essenza.nomina_electronica.envio.PublicacionNominael;
import com.essenza.nomina_electronica.envio.PublicacionNominael.Publicacion;
import com.essenza.nomina_electronica.observacion.NuevaObservacion;
import com.essenza.nomina_electronica.observacion.Observaciones;
import com.essenza.nomina_electronica.observacion.TipoObservacion;
import com.essenza.nomina_electronica.registro.EstadoRegistro;
import com.essenza.nomina_electronica.registro.Registros;
import com.essenza.nomina_electronica.registro.Registros.RegistroVigente;
import com.essenza.nomina_electronica.solicitud.AvanceSolicitud;
import com.essenza.nomina_electronica.solicitud.SolicitudEnProceso;
import com.essenza.nomina_electronica.validacion.RevisionRegistros;

/**
 * Solicitud de ENVIO:
 * <ol>
 *   <li>Apaga el conector de Dispapeles (flag en 0), como hacía el procedimiento, para que no envíe nada a medias.</li>
 *   <li>Revisa las respuestas de la DIAN: 200 pasa a ACEPTADO; otro código, a RECHAZADO con observación.</li>
 *   <li>Publica en NOMINAEL cada registro LISTO, completo o nada, y lo marca ENVIADO. Si el documento ya
 *       estaba igual (un envío anterior que se cortó), solo lo marca; si estaba distinto, no lo toca y lo anota.</li>
 *   <li>Los rechazados por la DIAN que se volvieron a generar reemplazan su documento en NOMINAEL (mismo código).</li>
 *   <li>Los registros ya enviados que cambiaron van como nota de ajuste de reemplazo, si la DIAN ya aceptó
 *       el documento anterior.</li>
 *   <li>Al final, si publicó algo, activa el conector (flag en 1) para que la tarea programada envíe a Dispapeles.</li>
 * </ol>
 * Un error de base de datos detiene la solicitud con el conector apagado; al retomarla sigue con los que faltaban.
 */
@Component
class OrquestadorEnvio {

    private static final Logger log = LoggerFactory.getLogger(OrquestadorEnvio.class);

    private final Registros registros;
    private final PublicacionNominael publicacion;
    private final ConectorDispapeles conector;
    private final Observaciones observaciones;
    private final RevisionRegistros revision;
    private final ServicioRespuestasDian respuestas;

    OrquestadorEnvio(Registros registros, PublicacionNominael publicacion, ConectorDispapeles conector,
            Observaciones observaciones, RevisionRegistros revision, ServicioRespuestasDian respuestas) {
        this.respuestas = respuestas;
        this.registros = registros;
        this.publicacion = publicacion;
        this.conector = conector;
        this.observaciones = observaciones;
        this.revision = revision;
    }

    void procesar(SolicitudEnProceso solicitud, AvanceSolicitud avance) {
        avance.cambiarEtapa(solicitud.id(), "Apagando el conector de Dispapeles");
        conector.apagar();
        avance.cambiarEtapa(solicitud.id(), "Revisando respuestas de la DIAN");
        respuestas.actualizar(solicitud.anio(), solicitud.mes(), solicitud.id());

        List<String> universo = solicitud.empleados();
        List<String> pendientes = solicitud.empleadosPendientes();
        if (!solicitud.empleadosDefinidos()) {
            avance.cambiarEtapa(solicitud.id(), "Buscando registros listos y ajustes pendientes");
            TreeSet<String> porEnviar = new TreeSet<>(registros.listosDelPeriodo(solicitud.anio(), solicitud.mes()));
            porEnviar.addAll(registros.pendientesDeAjuste(solicitud.anio(), solicitud.mes()));
            universo = List.copyOf(porEnviar);
            avance.definirEmpleados(solicitud.id(), universo);
            pendientes = universo;
        }

        int total = universo.size();
        int hechos = total - pendientes.size();
        int publicados = 0;
        for (String empleado : pendientes) {
            hechos++;
            avance.cambiarEtapa(solicitud.id(), "Enviando " + hechos + " de " + total);
            Resultado r = enviar(solicitud, empleado);
            if (r.publicado()) {
                publicados++;
            }
            avance.empleadoTerminado(solicitud.id(), empleado, r.conErrores(), r.mensaje());
        }

        if (publicados > 0 || solicitud.retomada()) {
            avance.cambiarEtapa(solicitud.id(), "Activando el conector de Dispapeles");
            conector.activar();
            log.info("Solicitud {}: {} registros publicados en NOMINAEL; conector de Dispapeles activado",
                    solicitud.id(), publicados);
        }
    }

    /**
     * Solicitud de ELIMINACION: publica la nota de eliminación de cada empleado de la lista. Solo de registros
     * ACEPTADO; el flag del conector se maneja igual que en ENVIO.
     */
    void eliminar(SolicitudEnProceso solicitud, AvanceSolicitud avance) {
        avance.cambiarEtapa(solicitud.id(), "Apagando el conector de Dispapeles");
        conector.apagar();
        avance.cambiarEtapa(solicitud.id(), "Revisando respuestas de la DIAN");
        respuestas.actualizar(solicitud.anio(), solicitud.mes(), solicitud.id());

        int total = solicitud.empleados().size();
        int hechos = total - solicitud.empleadosPendientes().size();
        int publicados = 0;
        for (String empleado : solicitud.empleadosPendientes()) {
            hechos++;
            avance.cambiarEtapa(solicitud.id(), "Eliminando " + hechos + " de " + total);
            Resultado r = eliminarEmpleado(solicitud, empleado);
            if (r.publicado()) {
                publicados++;
            }
            avance.empleadoTerminado(solicitud.id(), empleado, r.conErrores(), r.mensaje());
        }

        if (publicados > 0 || solicitud.retomada()) {
            avance.cambiarEtapa(solicitud.id(), "Activando el conector de Dispapeles");
            conector.activar();
            log.info("Solicitud {}: {} notas de eliminación publicadas en NOMINAEL; conector de Dispapeles activado",
                    solicitud.id(), publicados);
        }
    }

    private Resultado eliminarEmpleado(SolicitudEnProceso s, String empleado) {
        Optional<RegistroVigente> vigente = registros.vigente(s.anio(), s.mes(), empleado);
        if (vigente.isEmpty()) {
            return anotar(s, empleado, "El empleado no tiene registro en el periodo; no hay documento que eliminar.");
        }
        RegistroVigente r = vigente.get();
        if (r.estado() == EstadoRegistro.ELIMINACION_ENVIADA || r.estado() == EstadoRegistro.ELIMINADO) {
            return new Resultado(false, false, "La nota de eliminación ya se había enviado.");
        }
        if (r.estado() != EstadoRegistro.ACEPTADO) {
            return anotar(s, empleado, "Solo se elimina un documento aceptado por la DIAN; el registro está "
                    + r.estado() + ".");
        }
        Optional<com.essenza.nomina_electronica.registro.RegistroNomina> enviado = registros.enviado(s.anio(), s.mes(), empleado);
        if (enviado.isEmpty()) {
            return anotar(s, empleado, "No se encontró la versión enviada del registro.");
        }
        Publicacion p;
        try {
            p = publicacion.publicarEliminacion(enviado.get());
        } catch (DataAccessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("No se pudo publicar la nota de eliminación del empleado {} en la solicitud {}", empleado, s.id(), e);
            return anotar(s, empleado, "No se pudo publicar la nota de eliminación: " + e.getMessage());
        }
        if (p.resultado() == PublicacionNominael.Resultado.YA_ESTABA_DIFERENTE) {
            return anotar(s, empleado, "En NOMINAEL ya hay un documento con el código de la nota de eliminación y es "
                    + "distinto; no se tocó. Diferencias: "
                    + p.diferencias().entrySet().stream().map(Map.Entry::toString).collect(Collectors.joining(" | ")));
        }
        if (!registros.marcarEliminacionEnviada(r.id())) {
            return anotar(s, empleado, "Se publicó la nota de eliminación, pero el registro cambió mientras se enviaba; revisarlo.");
        }
        return new Resultado(true, false, "Nota de eliminación publicada.");
    }

    private Resultado enviar(SolicitudEnProceso s, String empleado) {
        Optional<RegistroVigente> vigente = registros.vigente(s.anio(), s.mes(), empleado);
        if (vigente.isEmpty()) {
            return anotar(s, empleado, "El empleado no tiene registro calculado en el periodo.");
        }
        RegistroVigente r = vigente.get();
        if (r.requiereAjuste()) {
            return enviarAjuste(s, empleado, r);
        }
        if (r.estado().bloqueado()) {
            return new Resultado(false, false, "Ya estaba enviado.");
        }
        if (r.estado() != EstadoRegistro.LISTO) {
            return anotar(s, empleado, "El registro está " + r.estado() + "; solo se envían registros LISTO.");
        }
        if (r.versionEnviada() != null) {
            return reenviarRechazado(s, empleado, r);
        }
        Publicacion p;
        try {
            p = publicacion.publicar(r.contenido());
        } catch (DataAccessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("No se pudo publicar el empleado {} en la solicitud {}", empleado, s.id(), e);
            return anotar(s, empleado, "No se pudo publicar: " + e.getMessage());
        }
        if (p.resultado() == PublicacionNominael.Resultado.YA_ESTABA_DIFERENTE) {
            String detalle = p.diferencias().entrySet().stream().map(Map.Entry::toString)
                    .collect(Collectors.joining(" | "));
            return anotar(s, empleado, "En NOMINAEL ya hay un documento con este código y es distinto; no se tocó. "
                    + "Diferencias: " + detalle);
        }
        if (!registros.marcarEnviado(r.id(), r.version())) {
            return anotar(s, empleado, "Se publicó en NOMINAEL, pero el registro cambió mientras se enviaba; revisarlo.");
        }
        return new Resultado(true, false, p.resultado() == PublicacionNominael.Resultado.YA_ESTABA_IGUAL
                ? "Ya estaba en NOMINAEL igual; quedó marcado como enviado." : null);
    }

    /** Un registro que la DIAN rechazó y se volvió a generar: reemplaza el documento en NOMINAEL con el mismo código. */
    private Resultado reenviarRechazado(SolicitudEnProceso s, String empleado, RegistroVigente r) {
        Publicacion p;
        try {
            p = publicacion.reemplazarRechazado(r.contenido());
        } catch (DataAccessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("No se pudo reenviar el rechazado del empleado {} en la solicitud {}", empleado, s.id(), e);
            return anotar(s, empleado, "No se pudo reenviar el documento rechazado: " + e.getMessage());
        }
        switch (p.resultado()) {
            case NO_ESTA_RECHAZADO -> {
                return anotar(s, empleado, "El registro ya se había enviado y el documento en NOMINAEL no tiene "
                        + "respuesta de rechazo (sin respuesta o aceptado); no se reemplazó.");
            }
            case SIN_RESPUESTA_ACEPTADA -> {
                return anotar(s, empleado, "No se pudo reenviar la nota de ajuste rechazada: el documento original "
                        + "no tiene respuesta 200 con CUNE.");
            }
            default -> {
            }
        }
        if (!registros.marcarEnviado(r.id(), r.version())) {
            return anotar(s, empleado, "Se reemplazó en NOMINAEL, pero el registro cambió mientras se enviaba; revisarlo.");
        }
        return new Resultado(true, false, "Reenviado después del rechazo de la DIAN, con la versión " + r.version() + ".");
    }

    /** Nota de ajuste de reemplazo con la versión vigente de un registro ya enviado. */
    private Resultado enviarAjuste(SolicitudEnProceso s, String empleado, RegistroVigente r) {
        List<String> errores = revision.revisar(r.contenido());
        if (!errores.isEmpty()) {
            return anotar(s, empleado, "La nota de ajuste no pasa la revisión: " + String.join(" ", errores));
        }
        Publicacion p;
        try {
            p = publicacion.publicarAjuste(r.contenido());
        } catch (DataAccessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("No se pudo publicar la nota de ajuste del empleado {} en la solicitud {}", empleado, s.id(), e);
            return anotar(s, empleado, "No se pudo publicar la nota de ajuste: " + e.getMessage());
        }
        switch (p.resultado()) {
            case SIN_RESPUESTA_ACEPTADA -> {
                return anotar(s, empleado, "La nota de ajuste espera a que la DIAN acepte el documento anterior "
                        + "(no hay respuesta 200 con CUNE en nel_respuestaenvio).");
            }
            case YA_ESTABA_DIFERENTE -> {
                return anotar(s, empleado, "Ya hay una nota de ajuste con este código y es distinta; no se tocó. "
                        + "Solo se admite un reemplazo por documento, como en el procedimiento. Diferencias: "
                        + p.diferencias().entrySet().stream().map(Map.Entry::toString).collect(Collectors.joining(" | ")));
            }
            default -> {
            }
        }
        if (!registros.marcarAjusteEnviado(r.id(), r.version())) {
            return anotar(s, empleado, "Se publicó la nota de ajuste, pero el registro cambió mientras se enviaba; revisarlo.");
        }
        return new Resultado(true, false, "Nota de ajuste (reemplazo) con la versión " + r.version() + ".");
    }

    private Resultado anotar(SolicitudEnProceso s, String empleado, String mensaje) {
        observaciones.registrar(new NuevaObservacion(s.id(), s.anio(), s.mes(), empleado, "envio",
                TipoObservacion.ENVIO, mensaje));
        return new Resultado(false, true, mensaje);
    }

    private record Resultado(boolean publicado, boolean conErrores, String mensaje) {
    }
}
