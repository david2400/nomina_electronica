package com.essenza.nomina_electronica.observacion.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.essenza.nomina_electronica.observacion.Observacion;
import com.essenza.nomina_electronica.observacion.Observaciones;

/** GET /api/observaciones?solicitudId=15: observaciones de una solicitud, para mostrarlas en PHP. */
@RestController
@RequestMapping("/api/observaciones")
class ObservacionController {

    private final Observaciones observaciones;

    ObservacionController(Observaciones observaciones) {
        this.observaciones = observaciones;
    }

    @GetMapping
    List<Observacion> deSolicitud(@RequestParam long solicitudId) {
        return observaciones.deSolicitud(solicitudId);
    }
}
