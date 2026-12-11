package com.essenza.nomina_electronica.envio;

import java.util.Map;
import java.util.Optional;

/** Respuestas de la DIAN que el conector de Dispapeles deja en nel_respuestaenvio de NOMINAEL. Solo lectura. */
public interface RespuestasDian {

    /**
     * @param codigo   código del documento que respondió la DIAN (el original o la nota de ajuste)
     * @param aceptada codigoRespuesta = 200
     * @param campos   columnas de la fila de nel_respuestaenvio con valor, tal como están
     */
    record Respuesta(String codigo, boolean aceptada, Map<String, String> campos) {
    }

    /**
     * Respuesta del último documento publicado del empleado en el periodo: la nota de ajuste si hay una en
     * nel_nominaamodificar, si no el documento original. Vacío si la DIAN todavía no ha respondido. Se espera
     * una sola respuesta por documento; si hay varias y una es 200, cuenta esa.
     */
    Optional<Respuesta> respuesta(int anio, int mes, String empleado);

    /** Respuesta de la nota de eliminación del empleado (código original + "2"). Vacío si no ha respondido. */
    Optional<Respuesta> respuestaEliminacion(int anio, int mes, String empleado);
}
