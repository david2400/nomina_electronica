package com.essenza.nomina_electronica.solicitud;

/** Para que otros módulos sepan si hay una solicitud corriendo, sin ver sus detalles. */
public interface SolicitudesEnCurso {

    /** true si hay una solicitud pendiente o en proceso. */
    boolean hayActiva();
}
