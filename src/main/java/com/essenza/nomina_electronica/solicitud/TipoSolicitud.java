package com.essenza.nomina_electronica.solicitud;

/**
 * INDIVIDUAL: la solicitud trae la lista de empleados a procesar.
 * MASIVA: todos los empleados del periodo; la lista la define el proceso al arrancar.
 * ENVIO: publica en NOMINAEL los registros listos y activa el conector de Dispapeles. Sin lista,
 * todos los registros LISTO del periodo; con lista, solo esos empleados.
 * ELIMINACION: publica la nota de eliminación de los empleados de la lista, que deben tener su documento
 * aceptado por la DIAN. Siempre lleva lista: la eliminación la aprueba quien la pide.
 */
public enum TipoSolicitud {
    INDIVIDUAL,
    MASIVA,
    ENVIO,
    ELIMINACION;

    /** true si el proceso define la lista de empleados al arrancar cuando la solicitud no la trae. */
    public boolean puedeDefinirEmpleados() {
        return this == MASIVA || this == ENVIO;
    }
}
