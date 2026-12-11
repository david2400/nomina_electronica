package com.essenza.nomina_electronica.orquestacion.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.essenza.nomina_electronica.orquestacion.aplicacion.ServicioRespuestasDian;
import com.essenza.nomina_electronica.orquestacion.aplicacion.ServicioRespuestasDian.Actualizacion;

/**
 * POST /api/respuestas-dian?anio=2026&amp;mes=5: marca ACEPTADO o RECHAZADO los registros enviados que la DIAN ya
 * respondió. Se puede llamar después de que corra el conector de Dispapeles; ENVIO también lo hace al empezar.
 */
@RestController
@RequestMapping("/api/respuestas-dian")
class RespuestasDianController {

    private final ServicioRespuestasDian servicio;

    RespuestasDianController(ServicioRespuestasDian servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    Actualizacion actualizar(@RequestParam int anio, @RequestParam int mes) {
        return servicio.actualizar(anio, mes);
    }

    @ExceptionHandler
    ProblemDetail invalida(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
