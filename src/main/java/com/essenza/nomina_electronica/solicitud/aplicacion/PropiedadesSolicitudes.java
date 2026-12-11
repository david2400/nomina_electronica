package com.essenza.nomina_electronica.solicitud.aplicacion;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param revision             cada cuánto se revisa si hay solicitudes por arrancar o retomar
 * @param umbralInterrupcion   tiempo sin avance tras el cual una solicitud EN_PROCESO que no
 *                             está corriendo en este servicio se considera interrumpida
 */
@ConfigurationProperties("app.solicitudes")
public record PropiedadesSolicitudes(Duration revision, Duration umbralInterrupcion) {

    public PropiedadesSolicitudes {
        if (revision == null) {
            revision = Duration.ofSeconds(30);
        }
        if (umbralInterrupcion == null) {
            umbralInterrupcion = Duration.ofMinutes(2);
        }
    }
}
