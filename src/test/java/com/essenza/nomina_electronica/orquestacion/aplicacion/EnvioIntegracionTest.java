package com.essenza.nomina_electronica.orquestacion.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

import com.essenza.nomina_electronica.BasesDePrueba;
import com.essenza.nomina_electronica.PruebaConBases;
import com.essenza.nomina_electronica.envio.PublicacionNominael;
import com.essenza.nomina_electronica.registro.Registros;

/**
 * Flujo completo con las tres bases de prueba: generar noviembre de 2026 (MASIVA) y enviarlo (ENVIO).
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "SERVICIO_TEST_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "NOMINAEL_TEST_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "NOMINA2_TEST_URL", matches = ".+")
class EnvioIntegracionTest extends PruebaConBases {

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired Registros registros;
    @Autowired PublicacionNominael publicacion;
    JdbcClient nominael;

    @BeforeEach
    void preparar() throws Exception {
        jdbc.sql("DELETE FROM observacion").update();
        jdbc.sql("DELETE FROM registro").update();
        jdbc.sql("DELETE FROM solicitud_empleado").update();
        jdbc.sql("DELETE FROM solicitud").update();
        BasesDePrueba.prepararNomina2(BasesDePrueba.conectar("NOMINA2_TEST"));
        nominael = BasesDePrueba.conectar("NOMINAEL_TEST");
        BasesDePrueba.prepararNominael(nominael);
        flag(0);
        solicitud("MASIVA");
        assertThat(registros.listosDelPeriodo(2026, 11)).containsExactly("101", "102");
    }

    @Test
    void publicaLoListoLoMarcaEnviadoYActivaElConector() throws Exception {
        // 102 ya tiene en NOMINAEL un documento distinto con su código: no se toca.
        nominael.sql("INSERT INTO dbo.nel_informaciongeneral (cod_numero_nomina, periodonomina, tipomoneda) VALUES ('202611102', 9, 'COP')")
                .update();

        long id = solicitud("ENVIO");

        mvc.perform(get("/api/solicitudes/" + id).header("X-Api-Key", CLAVE_API))
                .andExpect(jsonPath("$.estado").value("TERMINADA_CON_ERRORES"))
                .andExpect(jsonPath("$.procesados").value(2))
                .andExpect(jsonPath("$.conErrores").value(1));
        assertThat(estado("101")).isEqualTo("ENVIADO");
        assertThat(estado("102")).isEqualTo("LISTO");
        assertThat(jdbc.sql("SELECT mensaje FROM observacion WHERE empleado = '102' AND tipo = 'ENVIO'")
                .query(String.class).single()).contains("ya hay un documento").contains("periodonomina: 9 -> 5");
        assertThat(flagActual()).isEqualTo(1);

        // Lo publicado se lee igual al cálculo, con lo que se agrega al enviar.
        mvc.perform(get("/api/comparaciones/empleado").param("anio", "2026").param("mes", "11").param("empleado", "101")
                .header("X-Api-Key", CLAVE_API)).andExpect(jsonPath("$.resultado").value("IGUAL"));
        assertThat(nominael.sql("SELECT COUNT(*) FROM dbo.nel_informaciongeneral WHERE cod_numero_nomina = '202611101' AND fechagen IS NOT NULL AND horagen IS NOT NULL")
                .query(Integer.class).single()).isEqualTo(1);
        assertThat(nominael.sql("SELECT tipodocumento FROM dbo.nel_cabezadocumento WHERE cod_numero_nomina = '202611101'")
                .query(Integer.class).single()).isEqualTo(1);
        assertThat(nominael.sql("SELECT COUNT(*) FROM dbo.nel_basico b JOIN dbo.nel_devengados d ON b.cod_devengado = d.cod_devengado WHERE d.cod_numero_nomina = '202611101'")
                .query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void siYaEstabaIgualSoloLoMarcaYSinNadaListoNoActivaElConector() throws Exception {
        // Un envío anterior que se cortó después de escribir en NOMINAEL.
        publicacion.publicar(registros.vigente(2026, 11, "101").orElseThrow().contenido());
        publicacion.publicar(registros.vigente(2026, 11, "102").orElseThrow().contenido());

        long id = solicitud("ENVIO");
        mvc.perform(get("/api/solicitudes/" + id).header("X-Api-Key", CLAVE_API))
                .andExpect(jsonPath("$.estado").value("TERMINADA"));
        assertThat(estado("101")).isEqualTo("ENVIADO");
        assertThat(estado("102")).isEqualTo("ENVIADO");
        assertThat(nominael.sql("SELECT COUNT(*) FROM dbo.nel_informaciongeneral").query(Integer.class).single()).isEqualTo(2);
        assertThat(flagActual()).isEqualTo(1);

        flag(0);
        solicitud("ENVIO");
        assertThat(flagActual()).isEqualTo(0);
    }

    @Test
    void conElConectorActivoUnEnvioNuevoLoApagaMientrasEscribeYLoVuelveAActivar() throws Exception {
        flag(1);

        long id = solicitud("ENVIO");

        mvc.perform(get("/api/solicitudes/" + id).header("X-Api-Key", CLAVE_API))
                .andExpect(jsonPath("$.estado").value("TERMINADA"))
                .andExpect(jsonPath("$.procesados").value(2));
        assertThat(flagActual()).isEqualTo(1);
    }

    @Test
    void siCambiaDespuesDeEnviadoSeEnviaComoNotaDeAjusteCuandoLaDianAceptoElOriginal() throws Exception {
        solicitud("ENVIO");
        assertThat(estado("101")).isEqualTo("ENVIADO");

        // Se corrige la nómina de 101 después de enviada.
        nomina2().sql("UPDATE dbo.Nomina SET ValorDevengado = 2100000 WHERE IdEmpleado = 101 AND IdConcepto = 1 AND Estado = 'A' AND Mes = 11")
                .update();
        solicitud("MASIVA");
        assertThat(versiones("101")).isEqualTo("ENVIADO v2 enviada 1");
        assertThat(registros.pendientesDeAjuste(2026, 11)).containsExactly("101");

        // Sin respuesta 200 de la DIAN no se puede reemplazar.
        flag(0);
        solicitud("ENVIO");
        assertThat(versiones("101")).isEqualTo("ENVIADO v2 enviada 1");
        assertThat(jdbc.sql("SELECT COUNT(*) FROM observacion WHERE empleado = '101' AND tipo = 'ENVIO' AND mensaje LIKE '%espera a que la DIAN%'")
                .query(Integer.class).single()).isEqualTo(1);
        assertThat(flagActual()).isEqualTo(0);

        // La DIAN aceptó el original: ahora sí va la nota de reemplazo.
        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('202611101', 200, 'CUNE-ORIGINAL')").update();
        nominael.sql("UPDATE dbo.nel_numerosecuenciaxml SET consecutivo = 15 WHERE cod_numero_nomina = '202611101'").update();
        solicitud("ENVIO");

        assertThat(versiones("101")).isEqualTo("ENVIADO v2 enviada 2");
        assertThat(nominael.sql("SELECT CONCAT(cod_nominaamodificar, '|', cod_numero_nomina, '|', numeropred, '|', cunepred) FROM dbo.nel_nominaamodificar")
                .query(String.class).single()).isEqualTo("202611101|2026111011|CQN15|CUNE-ORIGINAL");
        assertThat(nominael.sql("SELECT CONCAT(tipodocumento, '|', tiponotadocumento, '|', CAST(devengadostotal AS INT)) FROM dbo.nel_cabezadocumento WHERE cod_numero_nomina = '2026111011'")
                .query(String.class).single()).isEqualTo("2|1|3304300");
        assertThat(nominael.sql("SELECT CAST(b.sueldotrabajado AS INT) FROM dbo.nel_basico b JOIN dbo.nel_devengados d ON b.cod_devengado = d.cod_devengado WHERE d.cod_numero_nomina = '2026111011'")
                .query(Integer.class).single()).isEqualTo(2100000);
        assertThat(flagActual()).isEqualTo(1);

        // El original tiene 200, pero lo último publicado es la nota: sigue ENVIADO hasta que la DIAN la acepte.
        respuestasDian().andExpect(jsonPath("$.aceptados").isEmpty());
        assertThat(versiones("101")).isEqualTo("ENVIADO v2 enviada 2");
        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('2026111011', 200, 'CUNE-AJUSTE')").update();
        respuestasDian().andExpect(jsonPath("$.aceptados[0]").value("101"));
        assertThat(versiones("101")).isEqualTo("ACEPTADO v2 enviada 2");
    }

    @Test
    void conRespuesta200QuedaAceptadoYConOtroCodigoRechazadoConLaRespuestaEnObservaciones() throws Exception {
        solicitud("ENVIO");
        respuestasDian().andExpect(jsonPath("$.enviados").value(2)).andExpect(jsonPath("$.aceptados").isEmpty())
                .andExpect(jsonPath("$.rechazados").isEmpty());

        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('202611101', 200, 'CUNE-101')").update();
        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('202611102', 99, NULL)").update();
        respuestasDian()
                .andExpect(jsonPath("$.aceptados.length()").value(1))
                .andExpect(jsonPath("$.aceptados[0]").value("101"))
                .andExpect(jsonPath("$.rechazados[0]").value("102"));
        assertThat(estado("101")).isEqualTo("ACEPTADO");
        assertThat(estado("102")).isEqualTo("RECHAZADO");
        assertThat(jdbc.sql("SELECT CONCAT(etapa, '|', tipo, '|', mensaje) FROM observacion WHERE empleado = '102'")
                .query(String.class).single())
                .isEqualTo("respuesta_dian|ENVIO|La DIAN no aceptó el documento 202611102. Al corregirlo y volver a generar, el "
                        + "siguiente ENVIO lo reemplaza. Respuesta: codigoRespuesta=99");

        // Repetirlo no cambia nada ni duplica la observación.
        respuestasDian().andExpect(jsonPath("$.enviados").value(0));
        assertThat(jdbc.sql("SELECT COUNT(*) FROM observacion").query(Integer.class).single()).isEqualTo(1);

        mvc.perform(post("/api/respuestas-dian").param("anio", "2026").param("mes", "13").header("X-Api-Key", CLAVE_API))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unRechazadoCorregidoSeReemplazaEnNominaelConElMismoCodigo() throws Exception {
        solicitud("ENVIO");
        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('202611101', 99, NULL)").update();
        respuestasDian().andExpect(jsonPath("$.rechazados[0]").value("101"));

        // Rechazado y sin volver a generar: el ENVIO no lo toca.
        solicitud("ENVIO");
        assertThat(versiones("101")).isEqualTo("RECHAZADO v1 enviada 1");

        nomina2().sql("UPDATE dbo.Nomina SET ValorDevengado = 2100000 WHERE IdEmpleado = 101 AND IdConcepto = 1 AND Estado = 'A' AND Mes = 11")
                .update();
        solicitud("MASIVA");
        assertThat(versiones("101")).isEqualTo("LISTO v2 enviada 1");
        flag(0);
        long id = solicitud("ENVIO");

        mvc.perform(get("/api/solicitudes/" + id).header("X-Api-Key", CLAVE_API))
                .andExpect(jsonPath("$.estado").value("TERMINADA"));
        assertThat(versiones("101")).isEqualTo("ENVIADO v2 enviada 2");
        assertThat(nominael.sql("SELECT COUNT(*) FROM dbo.nel_respuestaenvio").query(Integer.class).single()).isZero();
        assertThat(nominael.sql("SELECT COUNT(*) FROM dbo.nel_informaciongeneral WHERE cod_numero_nomina = '202611101'")
                .query(Integer.class).single()).isEqualTo(1);
        assertThat(nominael.sql("SELECT CAST(b.sueldotrabajado AS INT) FROM dbo.nel_basico b JOIN dbo.nel_devengados d ON b.cod_devengado = d.cod_devengado WHERE d.cod_numero_nomina = '202611101'")
                .query(Integer.class).list()).containsExactly(2100000);
        assertThat(nominael.sql("SELECT tiponotadocumento FROM dbo.nel_cabezadocumento WHERE cod_numero_nomina = '202611101'")
                .query(Integer.class).list()).hasSize(1).containsNull();
        assertThat(flagActual()).isEqualTo(1);
        mvc.perform(get("/api/comparaciones/empleado").param("anio", "2026").param("mes", "11").param("empleado", "101")
                .header("X-Api-Key", CLAVE_API)).andExpect(jsonPath("$.resultado").value("IGUAL"));
    }

    @Test
    void unaNotaDeAjusteRechazadaSeReemplazaComoNotaDeAjuste() throws Exception {
        solicitud("ENVIO");
        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('202611101', 200, 'CUNE-ORIGINAL')").update();
        nomina2().sql("UPDATE dbo.Nomina SET ValorDevengado = 2100000 WHERE IdEmpleado = 101 AND IdConcepto = 1 AND Estado = 'A' AND Mes = 11")
                .update();
        solicitud("MASIVA");
        solicitud("ENVIO");
        assertThat(versiones("101")).isEqualTo("ENVIADO v2 enviada 2");

        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('2026111011', 99, NULL)").update();
        respuestasDian().andExpect(jsonPath("$.rechazados[0]").value("101"));
        nomina2().sql("UPDATE dbo.Nomina SET ValorDevengado = 2200000 WHERE IdEmpleado = 101 AND IdConcepto = 1 AND Estado = 'A' AND Mes = 11")
                .update();
        solicitud("MASIVA");
        solicitud("ENVIO");

        assertThat(versiones("101")).isEqualTo("ENVIADO v3 enviada 3");
        assertThat(nominael.sql("SELECT CONCAT(cod_nominaamodificar, '|', cod_numero_nomina, '|', cunepred) FROM dbo.nel_nominaamodificar")
                .query(String.class).list()).containsExactly("202611101|2026111011|CUNE-ORIGINAL");
        assertThat(nominael.sql("SELECT cod_numero_nomina FROM dbo.nel_respuestaenvio").query(String.class).list())
                .containsExactly("202611101");
        assertThat(nominael.sql("SELECT CAST(b.sueldotrabajado AS INT) FROM dbo.nel_basico b JOIN dbo.nel_devengados d ON b.cod_devengado = d.cod_devengado WHERE d.cod_numero_nomina = '2026111011'")
                .query(Integer.class).list()).containsExactly(2200000);
        assertThat(nominael.sql("SELECT CAST(b.sueldotrabajado AS INT) FROM dbo.nel_basico b JOIN dbo.nel_devengados d ON b.cod_devengado = d.cod_devengado WHERE d.cod_numero_nomina = '202611101'")
                .query(Integer.class).list()).containsExactly(2000000);
    }

    @Test
    void laNotaDeEliminacionSePublicaComoElProcedimientoYConRespuesta200QuedaEliminado() throws Exception {
        solicitud("ENVIO");
        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('202611101', 200, 'CUNE-101')").update();
        flag(0);

        long id = solicitud("ELIMINACION", "101", "102");

        mvc.perform(get("/api/solicitudes/" + id).header("X-Api-Key", CLAVE_API))
                .andExpect(jsonPath("$.estado").value("TERMINADA_CON_ERRORES"))
                .andExpect(jsonPath("$.conErrores").value(1));
        assertThat(versiones("101")).isEqualTo("ELIMINACION_ENVIADA v1 enviada 1");
        assertThat(estado("102")).isEqualTo("ENVIADO");
        assertThat(jdbc.sql("SELECT mensaje FROM observacion WHERE empleado = '102'").query(String.class).single())
                .contains("Solo se elimina un documento aceptado").contains("ENVIADO");
        assertThat(nominael.sql("SELECT CONCAT(tipodocumento, '|', tiponotadocumento, '|', CAST(devengadostotal AS INT)) FROM dbo.nel_cabezadocumento WHERE cod_numero_nomina = '2026111012'")
                .query(String.class).single()).isEqualTo("2|2|3204300");
        assertThat(nominael.sql("SELECT COUNT(*) FROM dbo.nel_basico b JOIN dbo.nel_devengados d ON b.cod_devengado = d.cod_devengado WHERE d.cod_numero_nomina = '2026111012'")
                .query(Integer.class).single()).isEqualTo(1);
        assertThat(nominael.sql("SELECT COUNT(*) FROM dbo.nel_nominaamodificar").query(Integer.class).single()).isZero();
        assertThat(flagActual()).isEqualTo(1);

        // Repetirla no publica otra vez.
        solicitud("ELIMINACION", "101");
        assertThat(nominael.sql("SELECT COUNT(*) FROM dbo.nel_informaciongeneral WHERE cod_numero_nomina = '2026111012'")
                .query(Integer.class).single()).isEqualTo(1);

        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('2026111012', 200, 'CUNE-ELIMINACION')").update();
        respuestasDian().andExpect(jsonPath("$.eliminados[0]").value("101"));
        assertThat(estado("101")).isEqualTo("ELIMINADO");

        // Si vuelve a generar, el cálculo no se guarda sobre un documento eliminado.
        solicitud("MASIVA");
        assertThat(versiones("101")).isEqualTo("ELIMINADO v1 enviada 1");
        assertThat(jdbc.sql("SELECT COUNT(*) FROM observacion WHERE empleado = '101' AND mensaje LIKE '%se eliminó con nota de eliminación%'")
                .query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void unaEliminacionRechazadaVuelveAAceptado() throws Exception {
        solicitud("ENVIO");
        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('202611101', 200, 'CUNE-101')").update();
        solicitud("ELIMINACION", "101");
        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('2026111012', 99, NULL)").update();

        respuestasDian().andExpect(jsonPath("$.eliminacionesRechazadas[0]").value("101"));

        assertThat(estado("101")).isEqualTo("ACEPTADO");
        assertThat(jdbc.sql("SELECT mensaje FROM observacion WHERE empleado = '101'").query(String.class).single())
                .startsWith("La DIAN no aceptó la nota de eliminación 2026111012; el documento sigue aceptado.");
    }

    @Test
    void siUnEmpleadoEnviadoYaNoTieneNominaSeProponeLaEliminacion() throws Exception {
        solicitud("ENVIO");
        nomina2().sql("UPDATE dbo.Nomina SET Estado = 'X' WHERE IdEmpleado = 102 AND Mes = 11").update();

        solicitud("MASIVA");

        assertThat(estado("102")).isEqualTo("ENVIADO");
        assertThat(jdbc.sql("SELECT mensaje FROM observacion WHERE empleado = '102'").query(String.class).single())
                .contains("ya no tiene nómina").contains("ELIMINACION");
    }

    @Test
    void unEnvioRevisaLasRespuestasAlEmpezar() throws Exception {
        solicitud("ENVIO");
        nominael.sql("INSERT INTO dbo.nel_respuestaenvio VALUES ('202611102', 200, 'CUNE-102')").update();
        long id = solicitud("ENVIO");
        assertThat(estado("101")).isEqualTo("ENVIADO");
        assertThat(estado("102")).isEqualTo("ACEPTADO");
        mvc.perform(get("/api/solicitudes/" + id).header("X-Api-Key", CLAVE_API))
                .andExpect(jsonPath("$.estado").value("TERMINADA"));
    }

    private org.springframework.test.web.servlet.ResultActions respuestasDian() throws Exception {
        return mvc.perform(post("/api/respuestas-dian").param("anio", "2026").param("mes", "11").header("X-Api-Key", CLAVE_API))
                .andExpect(status().isOk());
    }

    @Test
    void siVuelveALoEnviadoAntesDelAjusteYaNoHaceFaltaLaNota() throws Exception {
        solicitud("ENVIO");
        nomina2().sql("UPDATE dbo.Nomina SET ValorDevengado = 2100000 WHERE IdEmpleado = 101 AND IdConcepto = 1 AND Estado = 'A' AND Mes = 11")
                .update();
        solicitud("MASIVA");
        assertThat(versiones("101")).isEqualTo("ENVIADO v2 enviada 1");

        nomina2().sql("UPDATE dbo.Nomina SET ValorDevengado = 2000000 WHERE IdEmpleado = 101 AND IdConcepto = 1 AND Estado = 'A' AND Mes = 11")
                .update();
        solicitud("MASIVA");

        assertThat(versiones("101")).isEqualTo("ENVIADO v1 enviada 1");
        assertThat(registros.pendientesDeAjuste(2026, 11)).isEmpty();
    }

    private JdbcClient nomina2() {
        return BasesDePrueba.conectar("NOMINA2_TEST");
    }

    private String versiones(String empleado) {
        return jdbc.sql("SELECT CONCAT(estado, ' v', version_vigente, ' enviada ', IFNULL(version_enviada, '-')) FROM registro WHERE anio = 2026 AND mes = 11 AND empleado = :e")
                .param("e", empleado).query(String.class).single();
    }

    private long solicitud(String tipo, String... empleados) throws Exception {
        String lista = empleados.length == 0 ? ""
                : ", \"empleados\": [\"" + String.join("\", \"", empleados) + "\"]";
        String location = mvc.perform(post("/api/solicitudes").header("X-Api-Key", CLAVE_API)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anio\": 2026, \"mes\": 11, \"tipo\": \"" + tipo + "\", \"solicitante\": \"david\"" + lista + "}"))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        Instant limite = Instant.now().plus(Duration.ofSeconds(30));
        while (mvc.perform(get("/api/solicitudes/activa").header("X-Api-Key", CLAVE_API))
                .andReturn().getResponse().getStatus() != 204) {
            assertThat(Instant.now()).as("la solicitud terminó a tiempo").isBefore(limite);
            Thread.sleep(50);
        }
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    private String estado(String empleado) {
        return jdbc.sql("SELECT estado FROM registro WHERE anio = 2026 AND mes = 11 AND empleado = :e")
                .param("e", empleado).query(String.class).single();
    }

    private void flag(int valor) {
        nominael.sql("UPDATE dbo.cron_envio_ne SET flag = :f WHERE nombre = 'CRON_NE'").param("f", valor).update();
    }

    private int flagActual() {
        return nominael.sql("SELECT CAST(flag AS INT) FROM dbo.cron_envio_ne WHERE nombre = 'CRON_NE'")
                .query(Integer.class).single();
    }
}
