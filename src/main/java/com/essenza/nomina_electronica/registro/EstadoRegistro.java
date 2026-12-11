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
    RECHAZADO;

    /** Un registro enviado o aceptado ya no se puede modificar. */
    public boolean bloqueado() {
        return this == ENVIADO || this == ACEPTADO;
    }
}
