package com.essenza.nomina_electronica.solicitud;

import java.util.Collection;

/**
 * Lo que usa el procesador para informar el avance. Cada llamada actualiza la hora del
 * último avance, que es lo que indica que la solicitud sigue viva.
 */
public interface AvanceSolicitud {

    /**
     * Define los empleados de una solicitud masiva. Solo se puede llamar una vez, mientras
     * la solicitud no tenga empleados.
     */
    void definirEmpleados(long solicitudId, Collection<String> empleados);

    /** Texto corto de la etapa actual, por ejemplo "Calculando" o "Publicando 3 de 8". */
    void cambiarEtapa(long solicitudId, String etapa);

    /** Marca un empleado como terminado y suma al porcentaje. Repetirla no cuenta dos veces. */
    void empleadoTerminado(long solicitudId, String empleado, boolean conErrores, String mensaje);
}
