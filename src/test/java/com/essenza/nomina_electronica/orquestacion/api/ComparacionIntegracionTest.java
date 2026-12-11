package com.essenza.nomina_electronica.orquestacion.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.essenza.nomina_electronica.BasesDePrueba;
import com.essenza.nomina_electronica.PruebaConBases;
import com.essenza.nomina_electronica.calculo.CalculadoraNomina;
import com.essenza.nomina_electronica.registro.RegistroNomina;

/**
 * Simula un mes ya generado por el procedimiento: copia a la NOMINAEL de prueba lo que calcula el
 * servicio para el empleado 101 y comprueba que la comparación lo lee igual, y que encuentra los cambios.
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "SERVICIO_TEST_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "NOMINAEL_TEST_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "NOMINA2_TEST_URL", matches = ".+")
class ComparacionIntegracionTest extends PruebaConBases {

    private static final Set<String> HIJAS_DEVENGADO = Set.of("nel_incapacidad", "nel_vacaciones", "nel_bonificacion",
            "nel_transporte", "nel_basico", "listacomisiones", "nel_her", "nel_otroconcepto", "nel_cesantias",
            "nel_auxilio", "nel_licencia", "nel_primas");
    private static final Set<String> HIJAS_DEDUCCION = Set.of("nel_fondopension", "nel_libranza", "nel_salud",
            "listapagosterceros", "nel_fondosp", "listaotrasdeducciones");

    @Autowired MockMvc mvc;
    @Autowired CalculadoraNomina calculadora;
    JdbcClient nominael;

    @BeforeEach
    void preparar() {
        BasesDePrueba.prepararNomina2(BasesDePrueba.conectar("NOMINA2_TEST"));
        nominael = BasesDePrueba.conectar("NOMINAEL_TEST");
        BasesDePrueba.prepararNominael(nominael);
        copiarANominael(calculadora.calcular(2026, 11, "101"));
    }

    @Test
    void loQueGeneroElProcedimientoSeLeeIgualAlCalculo() throws Exception {
        comparar("101").andExpect(status().isOk())
                .andExpect(jsonPath("$.resultado").value("IGUAL"))
                .andExpect(jsonPath("$.diferencias").isEmpty());
    }

    @Test
    void muestraLasDiferenciasPorSeccion() throws Exception {
        nominael.sql("UPDATE dbo.nel_basico SET sueldotrabajado = 1900000").update();
        nominael.sql("DELETE FROM dbo.listacomisiones").update();

        comparar("101").andExpect(jsonPath("$.resultado").value("DIFERENTE"))
                .andExpect(jsonPath("$.diferencias.nel_basico").value("sueldotrabajado: 1900000 -> 2000000"))
                .andExpect(jsonPath("$.diferencias.listacomisiones").value("antes 0 filas, ahora 1"));
    }

    @Test
    void resumenDeUnaMuestraDelMes() throws Exception {
        mvc.perform(get("/api/comparaciones/periodo").param("anio", "2026").param("mes", "11").param("limite", "10")
                        .header("X-Api-Key", CLAVE_API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.empleadosDelPeriodo").value(2))
                .andExpect(jsonPath("$.comparados").value(2))
                .andExpect(jsonPath("$.iguales").value(1))
                .andExpect(jsonPath("$.noEstanEnNominael").value(1))
                .andExpect(jsonPath("$.detalle[0].empleado").value("102"));
    }

    @Test
    void parametrosInvalidosResponden400() throws Exception {
        mvc.perform(get("/api/comparaciones/periodo").param("anio", "2026").param("mes", "13")
                .header("X-Api-Key", CLAVE_API)).andExpect(status().isBadRequest());
    }

    private ResultActions comparar(String empleado) throws Exception {
        return mvc.perform(get("/api/comparaciones/empleado").param("anio", "2026").param("mes", "11")
                .param("empleado", empleado).header("X-Api-Key", CLAVE_API));
    }

    /** Lo que haría el procedimiento: padres primero y las hijas con la llave generada del padre. */
    private void copiarANominael(RegistroNomina r) {
        long devengado = insertarConLlave("nel_devengados", "cod_devengado", r.seccion("nel_devengados").get(0));
        long deduccion = insertarConLlave("nel_deducciones", "cod_deduccion", r.seccion("nel_deducciones").get(0));
        r.secciones().forEach((tabla, filas) -> {
            if (tabla.equals("nel_devengados") || tabla.equals("nel_deducciones")) {
                return;
            }
            for (Map<String, String> fila : filas) {
                Map<String, Object> valores = new java.util.LinkedHashMap<>(fila);
                if (HIJAS_DEVENGADO.contains(tabla)) {
                    valores.put("cod_devengado", devengado);
                } else if (HIJAS_DEDUCCION.contains(tabla)) {
                    valores.put("cod_deduccion", deduccion);
                }
                insertar(tabla, valores, "");
            }
        });
    }

    private long insertarConLlave(String tabla, String llave, Map<String, String> fila) {
        return insertar(tabla, new java.util.LinkedHashMap<>(fila), " OUTPUT INSERTED." + llave);
    }

    private long insertar(String tabla, Map<String, Object> valores, String salida) {
        List<String> columnas = new ArrayList<>(valores.keySet());
        String sql = "INSERT INTO dbo." + tabla + " (" + String.join(", ", columnas) + ")" + salida + " VALUES ("
                + String.join(", ", columnas.stream().map(c -> ":" + c).toList()) + ")";
        var consulta = nominael.sql(sql);
        for (String c : columnas) {
            consulta = consulta.param(c, valores.get(c));
        }
        return salida.isEmpty() ? consulta.update() : consulta.query(Long.class).single();
    }
}
