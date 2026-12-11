package com.essenza.nomina_electronica.parametrizacion;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * La carga inicial de V4__parametrizacion.sql leída del mismo archivo, para las pruebas que no usan MySQL:
 * así prueban exactamente lo que queda en la base.
 */
public final class ParametrizacionInicial implements Parametrizacion {

    private static final Pattern CONCEPTO = Pattern.compile(
            "\\((\\d+), '([A-Z_]+)', (NULL|'[^']*'), (NULL|[\\d.]+), 202301, NULL, @motivo");
    private static final Pattern PARAMETRO = Pattern.compile("\\('([A-Z_0-9]+)', '([^']*)', 202301, NULL, @motivo");

    private final List<ReglaConcepto> reglas = new ArrayList<>();
    private final Map<Parametro, String> parametros = new EnumMap<>(Parametro.class);

    public ParametrizacionInicial() {
        String sql;
        try (InputStream in = getClass().getResourceAsStream("/db/migration/servicio/V4__parametrizacion.sql")) {
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        Matcher m = CONCEPTO.matcher(sql);
        while (m.find()) {
            reglas.add(new ReglaConcepto(Integer.parseInt(m.group(1)), Destino.valueOf(m.group(2)),
                    m.group(3).equals("NULL") ? null : m.group(3).replace("'", ""),
                    m.group(4).equals("NULL") ? null : new BigDecimal(m.group(4))));
        }
        Matcher p = PARAMETRO.matcher(sql);
        while (p.find()) {
            parametros.put(Parametro.valueOf(p.group(1)), p.group(2));
        }
        if (reglas.isEmpty() || parametros.size() != Parametro.values().length) {
            throw new IllegalStateException("No se pudo leer la carga inicial de V4__parametrizacion.sql");
        }
    }

    @Override
    public ParametrizacionPeriodo vigente(int anio, int mes) {
        return new ParametrizacionPeriodo(anio, mes, reglas, parametros);
    }

    public List<ReglaConcepto> reglas() {
        return reglas;
    }
}
