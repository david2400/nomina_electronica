package com.essenza.nomina_electronica.orquestacion.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.essenza.nomina_electronica.orquestacion.aplicacion.ServicioComparacion;
import com.essenza.nomina_electronica.orquestacion.aplicacion.ServicioComparacion.ComparacionEmpleado;
import com.essenza.nomina_electronica.orquestacion.aplicacion.ServicioComparacion.ComparacionPeriodo;

/**
 * Comparación del cálculo con lo que ya está en NOMINAEL. Solo lee.
 * <ul>
 * <li>GET /api/comparaciones/empleado?anio=2026&amp;mes=5&amp;empleado=101</li>
 * <li>GET /api/comparaciones/periodo?anio=2026&amp;mes=5&amp;limite=50</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/comparaciones")
class ComparacionController {

    private final ServicioComparacion servicio;

    ComparacionController(ServicioComparacion servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/empleado")
    ComparacionEmpleado empleado(@RequestParam int anio, @RequestParam int mes, @RequestParam String empleado) {
        return servicio.comparar(anio, mes, empleado.trim());
    }

    @GetMapping("/periodo")
    ComparacionPeriodo periodo(@RequestParam int anio, @RequestParam int mes,
            @RequestParam(defaultValue = "50") int limite) {
        return servicio.compararMuestra(anio, mes, limite);
    }

    @ExceptionHandler
    ProblemDetail invalida(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
