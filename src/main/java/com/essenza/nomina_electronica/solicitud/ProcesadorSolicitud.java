package com.essenza.nomina_electronica.solicitud;

/**
 * Hace el trabajo de una solicitud: calcular, revisar y guardar cada empleado.
 * Lo implementa el orquestador del proceso. El módulo solicitud se encarga de llamarlo
 * fuera de la petición web, de una solicitud a la vez, y de cerrarla al final:
 * <ul>
 *   <li>si {@link #procesar} termina normalmente, la solicitud queda TERMINADA
 *       (o TERMINADA_CON_ERRORES si algún empleado terminó con errores);</li>
 *   <li>si lanza una excepción, queda FALLIDA con el mensaje.</li>
 * </ul>
 * Debe ser seguro llamarlo de nuevo con la misma solicitud: tras un reinicio se vuelve a
 * llamar solo con los empleados pendientes.
 */
public interface ProcesadorSolicitud {

    void procesar(SolicitudEnProceso solicitud, AvanceSolicitud avance);
}
