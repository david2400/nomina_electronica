package com.essenza.nomina_electronica.orquestacion.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.essenza.nomina_electronica.PruebaConBases;
import com.essenza.nomina_electronica.calculo.CalculadoraNomina;
import com.essenza.nomina_electronica.calculo.ErrorCalculoException;
import com.essenza.nomina_electronica.registro.RegistroNomina;

/** El flujo completo contra SQL Server 2019, con una calculadora de prueba en lugar del cálculo real. */
@EnabledIfEnvironmentVariable(named = "SERVICIO_TEST_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "NOMINAEL_TEST_URL", matches = ".+")
@SpringBootTest
@AutoConfigureMockMvc
class OrquestacionIntegracionTest extends PruebaConBases {

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired @Qualifier("nominael") JdbcClient nominael;
    @Autowired CalculadoraDePrueba calculadora;

    @BeforeEach
    void limpiar() {
        jdbc.sql("DELETE FROM observacion").update();
        jdbc.sql("DELETE FROM registro").update();
        jdbc.sql("DELETE FROM solicitud_empleado").update();
        jdbc.sql("DELETE FROM solicitud").update();
        nominael.sql("UPDATE dbo.cron_envio_ne SET flag = 0").update();
        calculadora.resultados.clear();
    }

    @Test
    void cadaEmpleadoTerminaEnSuSalidaYLosErroresQuedanEnObservaciones() throws Exception {
        calculadora.resultados.put("101", registro("101", "2000000"));
        calculadora.resultados.put("102", incompleto("102"));
        calculadora.resultados.put("103", new ErrorCalculoException("El concepto 999 no está parametrizado"));

        long id = individual("101", "102", "103");

        mvc.perform(get("/api/solicitudes/" + id).header("X-Api-Key", CLAVE_API))
                .andExpect(jsonPath("$.estado").value("TERMINADA_CON_ERRORES"))
                .andExpect(jsonPath("$.procesados").value(3))
                .andExpect(jsonPath("$.conErrores").value(2));
        assertThat(estadoYVersion("101")).isEqualTo("LISTO v1");
        assertThat(estadoYVersion("102")).isEqualTo("CON_OBSERVACIONES v1");
        assertThat(estadoYVersion("103")).isEqualTo("sin registro");

        mvc.perform(get("/api/observaciones").param("solicitudId", String.valueOf(id)).header("X-Api-Key", CLAVE_API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.empleado == '102')].tipo").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is("VALIDACION"))))
                .andExpect(jsonPath("$[?(@.empleado == '103')].mensaje").value(
                        org.hamcrest.Matchers.contains("El concepto 999 no está parametrizado")));
    }

    @Test
    void soloGuardaVersionNuevaSiCambiaYLoEnviadoQuedaComoAjustePendiente() throws Exception {
        calculadora.resultados.put("101", registro("101", "2000000"));
        individual("101");
        assertThat(estadoYVersion("101")).isEqualTo("LISTO v1");

        individual("101"); // mismo resultado: no se guarda nada nuevo
        assertThat(estadoYVersion("101")).isEqualTo("LISTO v1");

        calculadora.resultados.put("101", registro("101", "2150000"));
        individual("101"); // cambió y no se ha enviado: versión 2
        assertThat(estadoYVersion("101")).isEqualTo("LISTO v2");

        jdbc.sql("UPDATE registro SET estado = 'ENVIADO', version_enviada = 2 WHERE empleado = '101'").update();
        calculadora.resultados.put("101", registro("101", "2300000"));
        long id = individual("101"); // ya se envió: lo enviado no se toca; la v3 queda como ajuste pendiente

        assertThat(estadoYVersion("101")).isEqualTo("ENVIADO v3");
        assertThat(jdbc.sql("SELECT version_enviada FROM registro WHERE empleado = '101'").query(Integer.class).single())
                .isEqualTo(2);
        String observacion = jdbc.sql("SELECT CONCAT(tipo, ': ', mensaje) FROM observacion WHERE solicitud_id = :id")
                .param("id", id).query(String.class).single();
        assertThat(observacion).startsWith("DIFERENCIA_EN_ENVIADO: El registro ya se envió y cambió")
                .contains("sueldotrabajado: 2150000 -> 2300000");
    }

    @Test
    void masivaDefineElUniversoYEliminaSoloLoNoEnviadoQueSobra() throws Exception {
        calculadora.resultados.put("101", registro("101", "1000"));
        calculadora.resultados.put("102", registro("102", "1000"));
        calculadora.resultados.put("103", registro("103", "1000"));
        individual("101", "102", "103");
        jdbc.sql("UPDATE registro SET estado = 'ENVIADO' WHERE empleado = '101'").update();

        // Ahora el periodo solo tiene a 103 y 104 (101 y 102 ya no aplican)
        calculadora.universo = List.of("103", "104");
        calculadora.resultados.put("104", registro("104", "1000"));
        crear("""
                {"anio": 2026, "mes": 11, "tipo": "MASIVA", "solicitante": "david"}
                """).andExpect(status().isAccepted());
        esperarFin();

        assertThat(estadoYVersion("101")).isEqualTo("ENVIADO v1"); // enviado: no se borra
        assertThat(estadoYVersion("102")).isEqualTo("sin registro"); // no enviado y sobra: se borra
        assertThat(estadoYVersion("103")).isEqualTo("LISTO v1");
        assertThat(estadoYVersion("104")).isEqualTo("LISTO v1");
    }

    @Test
    void conElConectorActivoSeGeneraIgualYElFlagNoSeToca() throws Exception {
        // El flag solo vuelve a 0 cuando un ENVIO va a escribir en NOMINAEL; generar no lo toca.
        nominael.sql("UPDATE dbo.cron_envio_ne SET flag = 1 WHERE nombre = 'CRON_NE'").update();
        calculadora.resultados.put("101", registro("101", "2000000"));

        individual("101");

        assertThat(estadoYVersion("101")).isEqualTo("LISTO v1");
        assertThat(nominael.sql("SELECT CAST(flag AS INT) FROM dbo.cron_envio_ne WHERE nombre = 'CRON_NE'")
                .query(Integer.class).single()).isEqualTo(1);
    }

    private long individual(String... empleados) throws Exception {
        String lista = String.join("\", \"", empleados);
        String location = crear("{\"anio\": 2026, \"mes\": 11, \"tipo\": \"INDIVIDUAL\", \"solicitante\": \"david\","
                + " \"empleados\": [\"" + lista + "\"]}")
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        esperarFin();
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    private ResultActions crear(String json) throws Exception {
        return mvc.perform(post("/api/solicitudes").header("X-Api-Key", CLAVE_API)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private void esperarFin() throws Exception {
        Instant limite = Instant.now().plus(Duration.ofSeconds(20));
        while (mvc.perform(get("/api/solicitudes/activa").header("X-Api-Key", CLAVE_API))
                .andReturn().getResponse().getStatus() != 204) {
            assertThat(Instant.now()).as("la solicitud terminó a tiempo").isBefore(limite);
            Thread.sleep(50);
        }
    }

    private String estadoYVersion(String empleado) {
        return jdbc.sql("SELECT CONCAT(estado, ' v', version_vigente) FROM registro WHERE empleado = :e")
                .param("e", empleado).query(String.class).optional().orElse("sin registro");
    }

    private static final List<String> SECCIONES = List.of(
            "nel_informaciongeneral", "nel_numerosecuenciaxml", "nel_periodo", "nel_pago",
            "nel_lugargeneracionxml", "nel_trabajador", "nel_devengados", "nel_deducciones");

    static RegistroNomina registro(String empleado, String sueldo) {
        String codigo = "202611" + empleado;
        Map<String, List<Map<String, String>>> s = new HashMap<>();
        SECCIONES.forEach(n -> s.put(n, List.of(Map.of("cod_numero_nomina", codigo))));
        s.put("nel_basico", List.of(Map.of("diastrabajados", "30", "sueldotrabajado", sueldo)));
        s.put("listafechapago", List.of(Map.of("cod_numero_nomina", codigo, "fechapago", "2026-11-30")));
        s.put("nel_cabezadocumento", List.of(Map.of("cod_numero_nomina", codigo, "devengadostotal", sueldo,
                "deduccionestotal", "0", "comprobantetotal", sueldo)));
        return new RegistroNomina(2026, 11, empleado, s);
    }

    static RegistroNomina incompleto(String empleado) {
        return new RegistroNomina(2026, 11, empleado,
                Map.of("nel_informaciongeneral", List.of(Map.of("cod_numero_nomina", "202611" + empleado))));
    }

    @TestConfiguration
    static class Configuracion {

        @Bean
        @org.springframework.context.annotation.Primary
        CalculadoraDePrueba calculadoraDePrueba() {
            return new CalculadoraDePrueba();
        }
    }

    /** Devuelve el registro (o lanza la excepción) que la prueba le dejó para cada empleado. */
    static class CalculadoraDePrueba implements CalculadoraNomina {

        final Map<String, Object> resultados = new ConcurrentHashMap<>();
        volatile List<String> universo = List.of();

        @Override
        public List<String> empleadosDelPeriodo(int anio, int mes) {
            return universo;
        }

        @Override
        public RegistroNomina calcular(int anio, int mes, String empleado) {
            Object r = resultados.get(empleado);
            if (r instanceof RuntimeException e) {
                throw e;
            }
            return (RegistroNomina) r;
        }
    }
}
