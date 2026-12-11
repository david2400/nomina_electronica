package com.essenza.nomina_electronica.solicitud.dominio;

import java.util.List;

public class SolicitudInvalidaException extends RuntimeException {

    private final List<String> errores;

    public SolicitudInvalidaException(List<String> errores) {
        super(String.join(" ", errores));
        this.errores = List.copyOf(errores);
    }

    public List<String> errores() {
        return errores;
    }
}
