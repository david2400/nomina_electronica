package com.essenza.nomina_electronica.parametrizacion.dominio;

/** Un cambio de parametrización que no se puede aplicar; el mensaje dice por qué. */
public class CambioInvalidoException extends RuntimeException {

    public CambioInvalidoException(String mensaje) {
        super(mensaje);
    }
}
