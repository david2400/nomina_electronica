package com.essenza.nomina_electronica.observacion;

public enum TipoObservacion {
    /** El cálculo no se pudo hacer (faltan datos, concepto sin parametrizar...). */
    CALCULO,
    /** El registro no pasó una regla de revisión. */
    VALIDACION,
    /** El registro cambió, pero ya se envió: requiere nota de ajuste. */
    DIFERENCIA_EN_ENVIADO,
    /** Error no previsto al procesar el empleado. */
    ERROR_INESPERADO,
    /** No se pudo publicar en NOMINAEL (no estaba listo, o ya había otro documento con el mismo código). */
    ENVIO
}
