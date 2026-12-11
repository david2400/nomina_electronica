package com.essenza.nomina_electronica.envio.infraestructura.nominael;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.essenza.nomina_electronica.envio.RespuestasDian;

@Component
class RespuestasDianNominael implements RespuestasDian {

    private final JdbcClient nominael;

    RespuestasDianNominael(@Qualifier(NominaelDataSourceConfig.NOMINAEL) JdbcClient nominael) {
        this.nominael = nominael;
    }

    /*
     * La nota de ajuste se reconoce por nel_nominaamodificar y no solo por el código original + "1",
     * porque ese código puede ser también el original de otro empleado (202611 + 12 + 1 = 202611 + 121).
     * Se leen todas las columnas para guardar en la observación lo que haya dejado Dispapeles.
     */
    @Override
    public Optional<Respuesta> respuesta(int anio, int mes, String empleado) {
        String original = String.format("%04d%02d%s", anio, mes, empleado);
        String ajuste = original + PublicadorNominael.REEMPLAZO;
        String codigo = nominael.sql("""
                SELECT CASE WHEN EXISTS (SELECT 1 FROM dbo.nel_nominaamodificar
                                         WHERE cod_nominaamodificar = :original AND cod_numero_nomina = :ajuste)
                            THEN :ajuste ELSE :original END
                """).param("original", original).param("ajuste", ajuste).query(String.class).single();
        return leer(codigo);
    }

    /*
     * El código de la eliminación (original + "2") también puede ser el original de otro empleado; por eso
     * se exige que ese documento sea una nota de eliminación (tiponotadocumento = 2).
     */
    @Override
    public Optional<Respuesta> respuestaEliminacion(int anio, int mes, String empleado) {
        String codigo = String.format("%04d%02d%s", anio, mes, empleado) + PublicadorNominael.ELIMINACION;
        boolean esEliminacion = nominael.sql("""
                SELECT COUNT(*) FROM dbo.nel_cabezadocumento WHERE cod_numero_nomina = :codigo AND tiponotadocumento = 2
                """).param("codigo", codigo).query(Integer.class).single() > 0;
        return esEliminacion ? leer(codigo) : Optional.empty();
    }

    private Optional<Respuesta> leer(String codigo) {
        List<Map<String, Object>> filas = nominael.sql("""
                SELECT TOP (1) * FROM dbo.nel_respuestaenvio
                WHERE cod_numero_nomina = :codigo
                ORDER BY CASE WHEN codigoRespuesta = 200 THEN 0 ELSE 1 END
                """).param("codigo", codigo).query().listOfRows();
        if (filas.isEmpty()) {
            return Optional.empty();
        }
        Map<String, String> campos = new LinkedHashMap<>();
        Integer codigoRespuesta = null;
        for (Map.Entry<String, Object> c : filas.get(0).entrySet()) {
            Object valor = c.getValue();
            if (c.getKey().equalsIgnoreCase("codigoRespuesta") && valor instanceof Number n) {
                codigoRespuesta = n.intValue();
            }
            if (valor != null && !c.getKey().equalsIgnoreCase("cod_numero_nomina")) {
                campos.put(c.getKey(), valor instanceof BigDecimal b ? b.stripTrailingZeros().toPlainString()
                        : valor.toString().trim());
            }
        }
        return Optional.of(new Respuesta(codigo, Integer.valueOf(200).equals(codigoRespuesta), campos));
    }
}
