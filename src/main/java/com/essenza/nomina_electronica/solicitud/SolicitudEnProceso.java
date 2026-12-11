package com.essenza.nomina_electronica.solicitud;

import java.util.List;

/**
 * Lo que recibe el procesador al iniciar o retomar una solicitud.
 *
 * @param empleados           todos los empleados de la solicitud
 * @param empleadosPendientes empleados que todavía no terminan
 * @param empleadosDefinidos  false en una masiva cuyo universo aún no se definió: el procesador
 *                            lo define con {@link AvanceSolicitud#definirEmpleados}
 * @param retomada            true si la solicitud se interrumpió (por ejemplo, un reinicio del
 *                            servidor) y se está continuando con los empleados que faltaban.
 */
public record SolicitudEnProceso(
        long id,
        int anio,
        int mes,
        TipoSolicitud tipo,
        List<String> empleados,
        List<String> empleadosPendientes,
        boolean empleadosDefinidos,
        boolean retomada) {

    public SolicitudEnProceso {
        empleados = List.copyOf(empleados);
        empleadosPendientes = List.copyOf(empleadosPendientes);
    }
}
