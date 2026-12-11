package com.essenza.nomina_electronica.parametrizacion;

import java.math.BigDecimal;

/**
 * A qué sección va un concepto de NOMINA2 en un periodo.
 *
 * @param subtipo    solo en las secciones que lo piden (ver {@link Destino#subtipos()})
 * @param porcentaje solo en HORA_EXTRA
 */
public record ReglaConcepto(int concepto, Destino destino, String subtipo, BigDecimal porcentaje) {

    /** El porcentaje sin ceros de sobra (80.00 de la base es 80), para comparar reglas por valor. */
    public ReglaConcepto {
        porcentaje = porcentaje == null ? null : new BigDecimal(porcentaje.stripTrailingZeros().toPlainString());
    }
}
