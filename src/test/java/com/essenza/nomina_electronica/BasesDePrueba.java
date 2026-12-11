package com.essenza.nomina_electronica;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Prepara las copias mínimas de NOMINA2 y de las tablas nel_* de NOMINAEL en bases de PRUEBA.
 * Antes de crear nada verifica que la base no sea real: si ya tiene la tabla principal
 * (dbo.Nomina o dbo.nel_informaciongeneral) sin la tabla de marca, se detiene sin tocarla.
 */
public final class BasesDePrueba {

    private static final String MARCA = "zz_base_de_prueba_nomina_electronica";

    private BasesDePrueba() {
    }

    public static JdbcClient conectar(String prefijoVariables) {
        return JdbcClient.create(new DriverManagerDataSource(System.getenv(prefijoVariables + "_URL"),
                System.getenv(prefijoVariables + "_USUARIO"), System.getenv(prefijoVariables + "_CLAVE")));
    }

    /** NOMINA2 de prueba: esquema y datos de noviembre de 2026 (empleados 101 y 102). */
    public static void prepararNomina2(JdbcClient jdbc) {
        verificarQueEsDePrueba(jdbc, "Nomina");
        ejecutar(jdbc, "nomina2/esquema-prueba.sql");
        ejecutar(jdbc, "nomina2/datos-prueba.sql");
    }

    /** Tablas nel_* vacías en la base de prueba que hace de NOMINAEL. */
    public static void prepararNominael(JdbcClient jdbc) {
        verificarQueEsDePrueba(jdbc, "nel_informaciongeneral");
        ejecutar(jdbc, "nominael/esquema-prueba.sql");
    }

    private static void verificarQueEsDePrueba(JdbcClient jdbc, String tablaPrincipal) {
        boolean tieneTabla = existe(jdbc, tablaPrincipal);
        if (tieneTabla && !existe(jdbc, MARCA)) {
            throw new IllegalStateException("La base de prueba tiene dbo." + tablaPrincipal
                    + " pero no la tabla de marca dbo." + MARCA + ": parece una base real y no se toca.");
        }
    }

    private static boolean existe(JdbcClient jdbc, String tabla) {
        return jdbc.sql("SELECT COUNT(*) FROM sys.tables WHERE name = :t AND schema_id = SCHEMA_ID('dbo')")
                .param("t", tabla).query(Integer.class).single() > 0;
    }

    private static void ejecutar(JdbcClient jdbc, String recurso) {
        try {
            String sql = new ClassPathResource(recurso).getContentAsString(StandardCharsets.UTF_8);
            for (String lote : sql.split("(?m)^GO\\s*$")) {
                if (!lote.isBlank()) {
                    jdbc.sql(lote).update();
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
