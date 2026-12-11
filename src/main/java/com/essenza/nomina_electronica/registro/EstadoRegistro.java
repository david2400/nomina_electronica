package com.essenza.nomina_electronica.registro;

public enum EstadoRegistro {
    /** Calculado y revisado; se puede enviar. */
    LISTO,
    /** Tiene observaciones; no se puede enviar hasta corregirlo. */
    CON_OBSERVACIONES,
    /** Entregado a Dispapeles, esperando respuesta. */
    ENVIADO,
    /** Aceptado por la DIAN. Solo se corrige con nota de ajuste. */
    ACEPTADO,
    /** Rechazado por la DIAN; vuelve a revisión y se puede corregir. */
    RECHAZADO,
    /** Se publicó la nota de eliminación de un documento aceptado; espera respuesta de la DIAN. */
    ELIMINACION_ENVIADA,
    /** La DIAN aceptó la nota de eliminación: el documento ya no vale. */
    ELIMINADO;

    /** Un registro publicado y vigente en la DIAN (o en camino) ya no se puede modificar. */
    public boolean bloqueado() {
        return this == ENVIADO || this == ACEPTADO || this == ELIMINACION_ENVIADA || this == ELIMINADO;
    }

    /** Enviado o aceptado: lo que cambie se manda como nota de ajuste. */
    public boolean admiteAjuste() {
        return this == ENVIADO || this == ACEPTADO;
    }
}
