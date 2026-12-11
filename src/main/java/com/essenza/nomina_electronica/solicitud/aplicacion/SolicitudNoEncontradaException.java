package com.essenza.nomina_electronica.solicitud.aplicacion;

public class SolicitudNoEncontradaException extends RuntimeException {

    public SolicitudNoEncontradaException(long id) {
        super("No existe la solicitud " + id + ".");
    }
}
