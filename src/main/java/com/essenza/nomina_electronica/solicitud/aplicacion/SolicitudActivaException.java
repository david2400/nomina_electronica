package com.essenza.nomina_electronica.solicitud.aplicacion;

import com.essenza.nomina_electronica.solicitud.dominio.Solicitud;

/** Ya hay una solicitud pendiente o en proceso. */
public class SolicitudActivaException extends RuntimeException {

    private final transient Solicitud activa;

    public SolicitudActivaException(Solicitud activa) {
        super(activa == null
                ? "Hay una generación en proceso."
                : "Hay una generación en proceso (" + activa.porcentaje() + " %).");
        this.activa = activa;
    }

    /** Puede ser null si terminó justo entre el rechazo y la consulta. */
    public Solicitud activa() {
        return activa;
    }
}
