package com.essenza.nomina_electronica.parametrizacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.essenza.nomina_electronica.PruebaConBases;

/** Cambios de parametrización por la API, contra MySQL. Deja la carga inicial como estaba. */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "SERVICIO_TEST_URL", matches = ".+")
class ParametrizacionIntegracionTest extends PruebaConBases {

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired Parametrizacion parametrizacion;

    @BeforeEach
    @AfterEach
    void restaurarCargaInicial() {
        jdbc.sql("DELETE FROM parametrizacion_concepto WHERE autor <> 'migracion'").update();
        jdbc.sql("DELETE FROM parametrizacion_parametro WHERE autor <> 'migracion'").update();
        for (String t : new String[] {"parametrizacion_concepto", "parametrizacion_parametro"}) {
            jdbc.sql("UPDATE " + t + " SET hasta = NULL, cerrada_por = NULL, fecha_cierre = NULL, anulada_por = NULL, "
                    + "fecha_anulacion = NULL WHERE autor = 'migracion'").update();
        }
        jdbc.sql("DELETE FROM solicitud_empleado").update();
        jdbc.sql("DELETE FROM observacion").update();
        jdbc.sql("DELETE FROM registro").update();
        jdbc.sql("DELETE FROM solicitud").update();
    }

    @Test
    void laBaseTieneLaCargaInicial() {
        assertThat(parametrizacion.vigente(2026, 11).reglas()).isEqualTo(new ParametrizacionInicial().reglas().stream()
                .sorted(java.util.Comparator.comparingInt(ReglaConcepto::concepto)).toList());
        assertThat(parametrizacion.vigente(2023, 1).parametros()).isEqualTo(new ParametrizacionInicial().vigente(2023, 1).parametros());
    }

    @Test
    void unCambioCierraLaReglaAnteriorYSoloAplicaDesdeSuPeriodo() throws Exception {
        concepto("{\"concepto\": 5, \"destino\": \"HORA_EXTRA\", \"subtipo\": \"5\", \"porcentaje\": 90, "
                + "\"anioDesde\": 2026, \"mesDesde\": 7, \"motivo\": \"Recargo dominical 90 %\", \"autor\": \"david\"}")
                .andExpect(status().isNoContent());

        assertThat(parametrizacion.vigente(2026, 6).regla(5).orElseThrow().porcentaje()).isEqualByComparingTo("80");
        assertThat(parametrizacion.vigente(2026, 7).regla(5).orElseThrow().porcentaje()).isEqualByComparingTo("90");
        mvc.perform(get("/api/parametrizacion/conceptos/5/historial").header("X-Api-Key", CLAVE_API))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].hasta").value(202606))
                .andExpect(jsonPath("$[0].cerradaPor").value("david"))
                .andExpect(jsonPath("$[1].desde").value(202607))
                .andExpect(jsonPath("$[1].motivo").value("Recargo dominical 90 %"));

        // Corregir desde el mismo periodo anula la regla equivocada, sin borrarla.
        concepto("{\"concepto\": 5, \"destino\": \"HORA_EXTRA\", \"subtipo\": \"5\", \"porcentaje\": 95, "
                + "\"anioDesde\": 2026, \"mesDesde\": 7, \"motivo\": \"Era 95\", \"autor\": \"david\"}")
                .andExpect(status().isNoContent());
        assertThat(parametrizacion.vigente(2026, 7).regla(5).orElseThrow().porcentaje()).isEqualByComparingTo("95");
        assertThat(jdbc.sql("SELECT COUNT(*) FROM parametrizacion_concepto WHERE concepto = 5 AND anulada_por = 'david'")
                .query(Integer.class).single()).isEqualTo(1);

        // No se mete un cambio antes de una regla posterior.
        concepto("{\"concepto\": 5, \"destino\": \"HORA_EXTRA\", \"subtipo\": \"5\", \"porcentaje\": 85, "
                + "\"anioDesde\": 2026, \"mesDesde\": 3, \"motivo\": \"x\", \"autor\": \"david\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("ya tiene una regla desde 2026-07")));
    }

    @Test
    void quitarLaReglaLoMandaAOtrosYLoSinCambioSeRechaza() throws Exception {
        concepto("{\"concepto\": 7, \"anioDesde\": 2026, \"mesDesde\": 1, \"motivo\": \"Comisiones como otros\", \"autor\": \"david\"}")
                .andExpect(status().isNoContent());
        assertThat(parametrizacion.vigente(2026, 1).regla(7)).isEmpty();
        assertThat(parametrizacion.vigente(2025, 12).regla(7)).isPresent();

        concepto("{\"concepto\": 12, \"destino\": \"TRANSPORTE\", \"anioDesde\": 2026, \"mesDesde\": 1, \"motivo\": \"x\", \"autor\": \"david\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("ya es esa")));
        concepto("{\"concepto\": 12, \"destino\": \"LICENCIA\", \"anioDesde\": 2026, \"mesDesde\": 1, \"motivo\": \"x\", \"autor\": \"david\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("necesita un subtipo")));
    }

    @Test
    void cambiaUnParametroYNoSeCambiaNadaConUnaSolicitudEnCurso() throws Exception {
        mvc.perform(post("/api/parametrizacion/parametros").header("X-Api-Key", CLAVE_API).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parametro\": \"PORCENTAJE_SALUD\", \"valor\": \"4.5\", \"anioDesde\": 2027, \"mesDesde\": 1, "
                                + "\"motivo\": \"Cambio de ley\", \"autor\": \"david\"}"))
                .andExpect(status().isNoContent());
        assertThat(parametrizacion.vigente(2027, 1).parametro(Parametro.PORCENTAJE_SALUD)).isEqualTo("4.5");
        assertThat(parametrizacion.vigente(2026, 12).parametro(Parametro.PORCENTAJE_SALUD)).isEqualTo("4");

        jdbc.sql("""
                INSERT INTO solicitud (anio, mes, tipo, estado, activa, solicitante, fecha_creacion, fecha_inicio, ultimo_avance)
                VALUES (2026, 11, 'MASIVA', 'EN_PROCESO', 1, 'otro', NOW(3), NOW(3), NOW(3))
                """).update();
        concepto("{\"concepto\": 7, \"anioDesde\": 2026, \"mesDesde\": 1, \"motivo\": \"x\", \"autor\": \"david\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("solicitud en proceso")));

        mvc.perform(get("/api/parametrizacion").param("anio", "2026").param("mes", "11").header("X-Api-Key", CLAVE_API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parametros.PREFIJO").value("CQN"));
        mvc.perform(get("/api/parametrizacion/catalogo").header("X-Api-Key", CLAVE_API))
                .andExpect(jsonPath("$.secciones.length()").value(Destino.values().length));
    }

    private ResultActions concepto(String cuerpo) throws Exception {
        return mvc.perform(post("/api/parametrizacion/conceptos").header("X-Api-Key", CLAVE_API)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }
}
