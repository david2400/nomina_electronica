package com.essenza.nomina_electronica.solicitud.api;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.essenza.nomina_electronica.solicitud.aplicacion.SolicitudActivaException;
import com.essenza.nomina_electronica.solicitud.aplicacion.SolicitudNoEncontradaException;
import com.essenza.nomina_electronica.solicitud.dominio.Solicitud;
import com.essenza.nomina_electronica.solicitud.dominio.SolicitudInvalidaException;

/** Respuestas de error en formato Problem Details (RFC 9457), con el mensaje en español. */
@RestControllerAdvice(assignableTypes = SolicitudController.class)
class ManejadorErroresSolicitud {

    @ExceptionHandler
    ProblemDetail invalida(SolicitudInvalidaException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        p.setTitle("Solicitud inválida");
        p.setProperty("errores", e.errores());
        return p;
    }

    @ExceptionHandler
    ProblemDetail activa(SolicitudActivaException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
        p.setTitle("Hay una generación en proceso");
        Solicitud s = e.activa();
        if (s != null) {
            p.setProperty("solicitudActiva", Map.of(
                    "id", s.id(),
                    "estado", s.estado(),
                    "porcentaje", s.porcentaje(),
                    "etapa", s.etapa() == null ? "" : s.etapa()));
        }
        return p;
    }

    @ExceptionHandler
    ProblemDetail noEncontrada(SolicitudNoEncontradaException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
        p.setTitle("Solicitud no encontrada");
        return p;
    }
}
