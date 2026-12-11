package com.essenza.nomina_electronica.observacion;

/**
 * @param etapa en qué parte del proceso se encontró, por ejemplo "calculo" o "validacion"
 */
public record NuevaObservacion(Long solicitudId, int anio, int mes, String empleado, String etapa,
        TipoObservacion tipo, String mensaje) {
}
