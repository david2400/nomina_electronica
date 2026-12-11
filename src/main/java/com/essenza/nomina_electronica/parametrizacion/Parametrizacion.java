package com.essenza.nomina_electronica.parametrizacion;

/** Lo que el resto del servicio puede pedirle a la parametrización. */
public interface Parametrizacion {

    /** Reglas de conceptos y parámetros vigentes en el periodo. */
    ParametrizacionPeriodo vigente(int anio, int mes);
}
