package com.essenza.nomina_electronica.registro;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pasa los valores leídos de la base al texto normalizado del registro: números sin ceros
 * sobrantes a la derecha y fechas en formato ISO (solo la fecha si la hora es medianoche).
 */
public final class Valores {

    private Valores() {
    }

    public static String texto(Object valor) {
        if (valor == null) {
            return null;
        }
        if (valor instanceof BigDecimal d) {
            return d.signum() == 0 ? "0" : d.stripTrailingZeros().toPlainString();
        }
        if (valor instanceof Double || valor instanceof Float) {
            return texto(new BigDecimal(valor.toString()));
        }
        if (valor instanceof Number n) {
            return n.toString();
        }
        if (valor instanceof Boolean b) {
            return b ? "1" : "0";
        }
        if (valor instanceof java.sql.Date d) {
            return d.toLocalDate().toString();
        }
        if (valor instanceof Timestamp t) {
            return texto(t.toLocalDateTime());
        }
        if (valor instanceof LocalDateTime t) {
            return t.toLocalTime().equals(LocalTime.MIDNIGHT) ? t.toLocalDate().toString() : t.toString();
        }
        if (valor instanceof LocalDate d) {
            return d.toString();
        }
        return valor.toString();
    }

    public static Map<String, String> fila(Map<String, ?> fila) {
        Map<String, String> normalizada = new LinkedHashMap<>();
        fila.forEach((columna, valor) -> normalizada.put(columna.toLowerCase(), texto(valor)));
        return normalizada;
    }

    /** Número de un valor normalizado; null y vacío cuentan como cero (como ISNULL en el procedimiento). */
    public static BigDecimal numero(String valor) {
        return valor == null || valor.isBlank() ? BigDecimal.ZERO : new BigDecimal(valor);
    }
}
