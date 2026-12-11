package com.essenza.nomina_electronica.solicitud.api;

import java.util.List;

import com.essenza.nomina_electronica.solicitud.TipoSolicitud;

/**
 * Cuerpo de POST /api/solicitudes.
 *
 * @param solicitante usuario de la aplicación PHP que pidió la generación
 * @param empleados   códigos de empleado; solo para INDIVIDUAL
 */
public record CrearSolicitudRequest(Integer anio, Integer mes, TipoSolicitud tipo, String solicitante,
        List<String> empleados) {
}
