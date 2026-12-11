package com.essenza.nomina_electronica.solicitud.api;

import java.time.LocalDateTime;
import java.util.List;

import com.essenza.nomina_electronica.solicitud.TipoSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.EmpleadoSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.EstadoEmpleado;
import com.essenza.nomina_electronica.solicitud.dominio.EstadoSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.Solicitud;

/**
 * Estado de una solicitud para mostrar en PHP. {@code empleados} es null mientras la
 * solicitud esté activa: el detalle solo se muestra al terminar.
 */
public record SolicitudResponse(
        long id,
        int anio,
        int mes,
        TipoSolicitud tipo,
        EstadoSolicitud estado,
        String solicitante,
        int total,
        int procesados,
        int conErrores,
        int porcentaje,
        String etapa,
        String mensajeError,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaInicio,
        LocalDateTime fechaFin,
        List<Empleado> empleados) {

    public record Empleado(String empleado, EstadoEmpleado estado, String mensaje) {
    }

    static SolicitudResponse de(Solicitud s, List<EmpleadoSolicitud> empleados) {
        List<Empleado> detalle = empleados == null ? null
                : empleados.stream().map(e -> new Empleado(e.empleado(), e.estado(), e.mensaje())).toList();
        return new SolicitudResponse(s.id(), s.anio(), s.mes(), s.tipo(), s.estado(), s.solicitante(), s.total(),
                s.procesados(), s.conErrores(), s.porcentaje(), s.etapa(), s.mensajeError(), s.fechaCreacion(),
                s.fechaInicio(), s.fechaFin(), detalle);
    }
}
