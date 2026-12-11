package com.essenza.nomina_electronica.solicitud;

/**
 * INDIVIDUAL: la solicitud trae la lista de empleados a procesar.
 * MASIVA: todos los empleados del periodo; la lista la define el proceso al arrancar.
 * ENVIO: publica en NOMINAEL los registros listos y activa el conector de Dispapeles. Sin lista,
 * todos los registros LISTO del periodo; con lista, solo esos empleados.
 */
public enum TipoSolicitud {
    INDIVIDUAL,
    MASIVA,
    ENVIO;

    /** true si el proceso define la lista de empleados al arrancar cuando la solicitud no la trae. */
    public boolean puedeDefinirEmpleados() {
        return this == MASIVA || this == ENVIO;
    }
}
