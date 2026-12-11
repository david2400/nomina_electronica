package com.essenza.nomina_electronica.solicitud.dominio;

import java.time.LocalDateTime;

import com.essenza.nomina_electronica.solicitud.TipoSolicitud;

/** Fotografía de una solicitud tal como está guardada. */
public record Solicitud(
        long id,
        int anio,
        int mes,
        TipoSolicitud tipo,
        EstadoSolicitud estado,
        String solicitante,
        int total,
        int procesados,
        int conErrores,
        String etapa,
        String mensajeError,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaInicio,
        LocalDateTime fechaFin,
        LocalDateTime ultimoAvance) {

    /** Porcentaje entero de avance. 0 mientras no se conozca el total. */
    public int porcentaje() {
        if (total <= 0) {
            return estado.activa() ? 0 : 100;
        }
        return (int) ((long) procesados * 100 / total);
    }
}
