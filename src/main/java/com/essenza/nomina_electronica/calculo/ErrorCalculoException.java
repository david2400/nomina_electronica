package com.essenza.nomina_electronica.calculo;

/** Un problema de datos de un empleado. No detiene la solicitud. */
public class ErrorCalculoException extends RuntimeException {

    public ErrorCalculoException(String mensaje) {
        super(mensaje);
    }

    public ErrorCalculoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
