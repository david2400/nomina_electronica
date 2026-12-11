package com.essenza.nomina_electronica.registro;

import java.util.Map;

/**
 * @param diferencias secciones que cambiaron frente a la versión vigente (vacío si es nuevo o no cambió)
 */
public record ResultadoGuardado(Accion accion, int version, Map<String, String> diferencias) {

    public enum Accion {
        /** No existía; se guardó la versión 1. */
        CREADO,
        /** Cambió y no se había enviado; se guardó una versión nueva. */
        NUEVA_VERSION,
        /** El contenido es igual a la versión vigente. */
        SIN_CAMBIOS,
        /**
         * Cambió, pero ya se envió: lo enviado no se toca. La versión nueva queda guardada como
         * vigente para enviarla como nota de ajuste (reemplazo) en el próximo ENVIO.
         */
        AJUSTE_PENDIENTE,
        /** Su documento se eliminó o se está eliminando con nota de eliminación: el cálculo no se guarda. */
        ELIMINADO
    }

    public ResultadoGuardado {
        diferencias = Map.copyOf(diferencias);
    }
}
