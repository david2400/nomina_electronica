package com.essenza.nomina_electronica.solicitud.dominio;

public enum EstadoSolicitud {
    PENDIENTE,
    EN_PROCESO,
    TERMINADA,
    TERMINADA_CON_ERRORES,
    FALLIDA;

    public boolean activa() {
        return this == PENDIENTE || this == EN_PROCESO;
    }
}
