package com.essenza.nomina_electronica.parametrizacion.dominio;

/** Periodo como número YYYYMM, que es como se guardan las vigencias. */
public final class Periodo {

    /** Primer periodo que calcula el servicio. */
    public static final int PRIMERO = 202301;

    private Periodo() {
    }

    public static int de(int anio, int mes) {
        if (anio < 2000 || anio > 2100 || mes < 1 || mes > 12) {
            throw new CambioInvalidoException("Periodo inválido: " + anio + "-" + mes + ".");
        }
        return anio * 100 + mes;
    }

    public static int anterior(int periodo) {
        int anio = periodo / 100;
        int mes = periodo % 100;
        return mes == 1 ? (anio - 1) * 100 + 12 : periodo - 1;
    }

    public static String texto(int periodo) {
        return String.format("%04d-%02d", periodo / 100, periodo % 100);
    }
}
