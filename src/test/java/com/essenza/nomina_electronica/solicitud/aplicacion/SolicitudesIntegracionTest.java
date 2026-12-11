package com.essenza.nomina_electronica.solicitud.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.essenza.nomina_electronica.PruebaConBases;
import com.essenza.nomina_electronica.solicitud.AvanceSolicitud;
import com.essenza.nomina_electronica.solicitud.ProcesadorSolicitud;
import com.essenza.nomina_electronica.solicitud.SolicitudEnProceso;
import com.essenza.nomina_electronica.solicitud.dominio.EstadoSolicitud;
import com.essenza.nomina_electronica.solicitud.infraestructura.SolicitudRepositorio;

/** Prueba de punta a punta del módulo contra SQL Server 2019: API, base de datos y ejecución en segundo plano. */
@EnabledIfEnvironmentVariable(named = "SERVICIO_TEST_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "NOMINAEL_TEST_URL", matches = ".+")
@SpringBootTest
@AutoConfigureMockMvc
class SolicitudesIntegracionTest extends PruebaConBases {

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired SolicitudRepositorio repositorio;
    @Autowired EjecutorSolicitudes ejecutor;
    @Autowired ProcesadorDePrueba procesador;
    @Autowired java.time.Clock reloj;

    @BeforeEach
    void limpiar() {
        // Otras pruebas dejan registros y observaciones que apuntan a solicitudes.
        jdbc.sql("DELETE FROM observacion").update();
        jdbc.sql("DELETE FROM registro").update();
        jdbc.sql("DELETE FROM solicitud_empleado").update();
        jdbc.sql("DELETE FROM solicitud").update();
        procesador.reiniciar();
    }

    @AfterEach
    void soltar() {
        procesador.soltar();
        esperarSinActiva();
    }

    @Test
    void sinClaveResponde401() throws Exception {
        mvc.perform(get("/api/solicitudes/activa")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/solicitudes/activa").header("X-Api-Key", "otra")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthQuedaAbierto() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void solicitudInvalidaResponde400ConLosErrores() throws Exception {
        crear("""
                {"anio": 2026, "mes": 13, "tipo": "INDIVIDUAL", "solicitante": "david", "empleados": []}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.length()").value(2));
    }

    @Test
    void procesaEnSegundoPlanoMuestraAvanceYRechazaOtraMientrasCorre() throws Exception {
        procesador.alProcesar((s, avance) -> {
            avance.cambiarEtapa(s.id(), "Calculando");
            avance.empleadoTerminado(s.id(), "101", false, null);
            procesador.pausar(); // queda a medias hasta que la prueba lo suelte
            avance.empleadoTerminado(s.id(), "101", false, null); // repetido: no cuenta dos veces
            avance.empleadoTerminado(s.id(), "102", true, "Falta el salario básico");
            // 103 no se informa: al terminar se marca como error
        });

        String location = crear("""
                {"anio": 2026, "mes": 11, "tipo": "INDIVIDUAL", "solicitante": "david",
                 "empleados": ["101", "102", "103"]}
                """)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.total").value(3))
                .andReturn().getResponse().getHeader("Location");

        procesador.esperarPausa();

        mvc.perform(get("/api/solicitudes/activa").header("X-Api-Key", CLAVE_API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PROCESO"))
                .andExpect(jsonPath("$.porcentaje").value(33))
                .andExpect(jsonPath("$.etapa").value("Calculando"))
                .andExpect(jsonPath("$.empleados").doesNotExist());

        crear("""
                {"anio": 2026, "mes": 11, "tipo": "MASIVA", "solicitante": "otra persona"}
                """)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.solicitudActiva.porcentaje").value(33));

        procesador.soltar();
        esperarSinActiva();

        mvc.perform(get(location).header("X-Api-Key", CLAVE_API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("TERMINADA_CON_ERRORES"))
                .andExpect(jsonPath("$.porcentaje").value(100))
                .andExpect(jsonPath("$.procesados").value(3))
                .andExpect(jsonPath("$.conErrores").value(2))
                .andExpect(jsonPath("$.empleados[0].estado").value("PROCESADO"))
                .andExpect(jsonPath("$.empleados[1].mensaje").value("Falta el salario básico"))
                .andExpect(jsonPath("$.empleados[2].mensaje").value(ServicioAvance.SIN_PROCESAR));

        mvc.perform(get("/api/solicitudes/activa").header("X-Api-Key", CLAVE_API))
                .andExpect(status().isNoContent());
    }

    @Test
    void masivaDefineSusEmpleadosAlArrancar() throws Exception {
        procesador.alProcesar((s, avance) -> {
            assertThat(s.empleadosPendientes()).isEmpty();
            assertThat(s.empleadosDefinidos()).isFalse();
            avance.definirEmpleados(s.id(), List.of("201", "202"));
            avance.empleadoTerminado(s.id(), "201", false, null);
            avance.empleadoTerminado(s.id(), "202", false, null);
        });

        long id = idDe(crear("""
                {"anio": 2026, "mes": 11, "tipo": "MASIVA", "solicitante": "david"}
                """).andExpect(status().isAccepted()));
        esperarSinActiva();

        var s = repositorio.buscar(id).orElseThrow();
        assertThat(s.estado()).isEqualTo(EstadoSolicitud.TERMINADA);
        assertThat(s.total()).isEqualTo(2);
        assertThat(s.procesados()).isEqualTo(2);
    }

    @Test
    void siElProcesadorFallaLaSolicitudQuedaFallidaYLiberaElTurno() throws Exception {
        procesador.alProcesar((s, avance) -> {
            throw new IllegalStateException("No hay conexión con NOMINA2");
        });

        long id = idDe(crear("""
                {"anio": 2026, "mes": 11, "tipo": "INDIVIDUAL", "solicitante": "david", "empleados": ["101"]}
                """));
        esperarSinActiva();

        var s = repositorio.buscar(id).orElseThrow();
        assertThat(s.estado()).isEqualTo(EstadoSolicitud.FALLIDA);
        assertThat(s.mensajeError()).isEqualTo("No hay conexión con NOMINA2");
    }

    @Test
    void soloUnaDeVariasPeticionesSimultaneasQuedaRegistrada() throws Exception {
        procesador.alProcesar((s, avance) -> procesador.pausar());

        int peticiones = 8;
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(peticiones);
        List<Future<Integer>> respuestas = new ArrayList<>();
        for (int i = 0; i < peticiones; i++) {
            Callable<Integer> pedido = () -> {
                salida.await();
                return crear("""
                        {"anio": 2026, "mes": 11, "tipo": "MASIVA", "solicitante": "david"}
                        """).andReturn().getResponse().getStatus();
            };
            respuestas.add(hilos.submit(pedido));
        }
        salida.countDown();
        List<Integer> estados = new ArrayList<>();
        for (Future<Integer> r : respuestas) {
            estados.add(r.get(30, TimeUnit.SECONDS));
        }
        hilos.shutdown();

        assertThat(Collections.frequency(estados, 202)).isEqualTo(1);
        assertThat(Collections.frequency(estados, 409)).isEqualTo(peticiones - 1);
    }

    @Test
    void retomaUnaSolicitudInterrumpidaSoloConLosEmpleadosPendientes() {
        // Simula un reinicio del servidor: quedó EN_PROCESO, sin avance hace 10 minutos, con 101 ya procesado.
        LocalDateTime hace10 = LocalDateTime.now(reloj).minusMinutes(10);
        jdbc.sql("""
                INSERT INTO solicitud (anio, mes, tipo, estado, activa, solicitante, total, procesados,
                                       fecha_creacion, fecha_inicio, ultimo_avance)
                VALUES (2026, 11, 'INDIVIDUAL', 'EN_PROCESO', 1, 'david', 3, 1, :t, :t, :t)
                """).param("t", hace10).update();
        long id = jdbc.sql("SELECT id FROM solicitud WHERE activa = 1").query(Long.class).single();
        repositorio.insertarEmpleados(id, List.of("101", "102", "103"));
        jdbc.sql("UPDATE solicitud_empleado SET estado = 'PROCESADO' WHERE solicitud_id = :id AND empleado = '101'")
                .param("id", id).update();

        List<SolicitudEnProceso> recibidas = Collections.synchronizedList(new ArrayList<>());
        procesador.alProcesar((s, avance) -> {
            recibidas.add(s);
            s.empleadosPendientes().forEach(e -> avance.empleadoTerminado(s.id(), e, false, null));
        });

        ejecutor.programar();
        esperarSinActiva();

        assertThat(recibidas).hasSize(1);
        assertThat(recibidas.get(0).retomada()).isTrue();
        assertThat(recibidas.get(0).empleadosPendientes()).containsExactly("102", "103");
        assertThat(recibidas.get(0).empleados()).containsExactly("101", "102", "103");
        var s = repositorio.buscar(id).orElseThrow();
        assertThat(s.estado()).isEqualTo(EstadoSolicitud.TERMINADA);
        assertThat(s.procesados()).isEqualTo(3);
    }

    @Test
    void noRetomaUnaSolicitudQueSigueAvanzando() {
        LocalDateTime recien = LocalDateTime.now(reloj);
        jdbc.sql("""
                INSERT INTO solicitud (anio, mes, tipo, estado, activa, solicitante, total,
                                       fecha_creacion, fecha_inicio, ultimo_avance)
                VALUES (2026, 11, 'MASIVA', 'EN_PROCESO', 1, 'david', 0, :t, :t, :t)
                """).param("t", recien).update();
        procesador.alProcesar((s, avance) -> {
            throw new AssertionError("No debía retomarla");
        });

        ejecutor.ejecutar();

        assertThat(repositorio.activa()).get().extracting(x -> x.estado()).isEqualTo(EstadoSolicitud.EN_PROCESO);
        jdbc.sql("UPDATE solicitud SET estado = 'FALLIDA', activa = NULL").update();
    }

    private ResultActions crear(String json) throws Exception {
        return mvc.perform(post("/api/solicitudes").header("X-Api-Key", CLAVE_API)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static long idDe(ResultActions r) throws Exception {
        String location = r.andExpect(header().exists("Location")).andReturn().getResponse().getHeader("Location");
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    private void esperarSinActiva() {
        Instant limite = Instant.now().plus(Duration.ofSeconds(20));
        while (repositorio.activa().isPresent()) {
            if (Instant.now().isAfter(limite)) {
                throw new AssertionError("La solicitud no terminó a tiempo: " + repositorio.activa());
            }
            dormir(50);
        }
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @TestConfiguration
    static class Configuracion {

        @Bean
        @org.springframework.context.annotation.Primary
        ProcesadorDePrueba procesadorDePrueba() {
            return new ProcesadorDePrueba();
        }
    }

    /** Procesador controlable desde la prueba. */
    static class ProcesadorDePrueba implements ProcesadorSolicitud {

        private volatile BiConsumer<SolicitudEnProceso, AvanceSolicitud> comportamiento = (s, a) -> { };
        private volatile CountDownLatch enPausa = new CountDownLatch(1);
        private volatile CountDownLatch liberar = new CountDownLatch(1);

        void reiniciar() {
            comportamiento = (s, a) -> { };
            enPausa = new CountDownLatch(1);
            liberar = new CountDownLatch(1);
        }

        void alProcesar(BiConsumer<SolicitudEnProceso, AvanceSolicitud> c) {
            comportamiento = c;
        }

        void pausar() {
            enPausa.countDown();
            try {
                liberar.await(20, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        void esperarPausa() throws InterruptedException {
            assertThat(enPausa.await(20, TimeUnit.SECONDS)).as("el procesador arrancó").isTrue();
        }

        void soltar() {
            liberar.countDown();
        }

        @Override
        public void procesar(SolicitudEnProceso solicitud, AvanceSolicitud avance) {
            comportamiento.accept(solicitud, avance);
        }
    }
}
