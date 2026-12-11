package com.essenza.nomina_electronica.envio.infraestructura.nominael;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.essenza.nomina_electronica.envio.RegistrosPublicados;
import com.essenza.nomina_electronica.envio.infraestructura.nominael.EsquemaNominael.Seccion;
import com.essenza.nomina_electronica.registro.RegistroNomina;
import com.essenza.nomina_electronica.registro.Valores;

/** Lee de NOMINAEL, sin bloquear ni escribir, lo que el procedimiento ya generó para un empleado. */
@Component
class LectorNominael implements RegistrosPublicados {

    private final JdbcClient nominael;

    LectorNominael(@Qualifier(NominaelDataSourceConfig.NOMINAEL) JdbcClient nominael) {
        this.nominael = nominael;
    }

    @Override
    public Optional<RegistroNomina> leer(int anio, int mes, String empleado) {
        return leer(anio, mes, empleado, String.format("%04d%02d%s", anio, mes, empleado));
    }

    /** Lee el documento con un código dado (por ejemplo, el de una nota de ajuste). */
    Optional<RegistroNomina> leer(int anio, int mes, String empleado, String codigo) {
        Map<String, List<Map<String, String>>> secciones = new LinkedHashMap<>();
        for (Seccion s : EsquemaNominael.SECCIONES) {
            List<Map<String, String>> filas = nominael.sql(consulta(s)).param("codigo", codigo).query().listOfRows()
                    .stream().map(Valores::fila).toList();
            if (!filas.isEmpty()) {
                secciones.put(s.tabla(), filas);
            }
        }
        if (!secciones.containsKey("nel_informaciongeneral")) {
            return Optional.empty();
        }
        return Optional.of(new RegistroNomina(anio, mes, empleado, secciones));
    }

    static String consulta(Seccion s) {
        String columnas = s.columnas().stream().map(c -> "t.[" + c + "]").collect(Collectors.joining(", "));
        return switch (s.padre()) {
            case NINGUNO -> "SELECT t.[cod_numero_nomina], " + columnas + " FROM dbo.[" + s.tabla() + "] t"
                    + " WHERE t.cod_numero_nomina = :codigo";
            case DEVENGADO -> "SELECT " + columnas + " FROM dbo.[" + s.tabla() + "] t"
                    + " INNER JOIN dbo.nel_devengados p ON t.cod_devengado = p.cod_devengado"
                    + " WHERE p.cod_numero_nomina = :codigo";
            case DEDUCCION -> "SELECT " + columnas + " FROM dbo.[" + s.tabla() + "] t"
                    + " INNER JOIN dbo.nel_deducciones p ON t.cod_deduccion = p.cod_deduccion"
                    + " WHERE p.cod_numero_nomina = :codigo";
        };
    }
}
