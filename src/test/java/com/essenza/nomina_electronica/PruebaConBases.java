package com.essenza.nomina_electronica;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base de las pruebas que necesitan bases reales: un MySQL para las tablas del servicio y un
 * SQL Server que hace de NOMINAEL (y de NOMINA2, que aún no se usa en pruebas).
 * Cada prueba hija lleva @EnabledIfEnvironmentVariable: solo corren si están definidas
 * SERVICIO_TEST_URL/USUARIO/CLAVE y NOMINAEL_TEST_URL/USUARIO/CLAVE, apuntando a bases de
 * PRUEBA (nunca a producción): Flyway crea las tablas en el MySQL, las pruebas las vacían y en
 * el SQL Server se crea dbo.cron_envio_ne.
 */
public abstract class PruebaConBases {

    public static final String CLAVE_API = "clave-de-prueba-de-al-menos-32-caracteres";

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", () -> System.getenv("SERVICIO_TEST_URL"));
        registro.add("spring.datasource.username", () -> System.getenv("SERVICIO_TEST_USUARIO"));
        registro.add("spring.datasource.password", () -> System.getenv("SERVICIO_TEST_CLAVE"));
        String url = System.getenv("NOMINAEL_TEST_URL");
        String usuario = System.getenv("NOMINAEL_TEST_USUARIO");
        String clave = System.getenv("NOMINAEL_TEST_CLAVE");
        registro.add("app.datasource.nominael.url", () -> url);
        registro.add("app.datasource.nominael.username", () -> usuario);
        registro.add("app.datasource.nominael.password", () -> clave);
        // NOMINA2: su propia base de prueba si está definida; si no, la de NOMINAEL (no se consulta).
        boolean hayNomina2 = System.getenv("NOMINA2_TEST_URL") != null;
        registro.add("app.datasource.nomina2.url", () -> hayNomina2 ? System.getenv("NOMINA2_TEST_URL") : url);
        registro.add("app.datasource.nomina2.username", () -> hayNomina2 ? System.getenv("NOMINA2_TEST_USUARIO") : usuario);
        registro.add("app.datasource.nomina2.password", () -> hayNomina2 ? System.getenv("NOMINA2_TEST_CLAVE") : clave);
        registro.add("app.seguridad.api-key", () -> CLAVE_API);
        registro.add("app.solicitudes.revision", () -> "PT1H");
        prepararCronEnvio(url, usuario, clave);
    }

    /** Crea dbo.cron_envio_ne en el SQL Server de prueba, con el envío apagado. */
    private static void prepararCronEnvio(String url, String usuario, String clave) {
        try (Connection c = DriverManager.getConnection(url, usuario, clave); Statement st = c.createStatement()) {
            st.execute("""
                    IF OBJECT_ID('dbo.cron_envio_ne') IS NULL
                        CREATE TABLE dbo.cron_envio_ne (nombre VARCHAR(50) NOT NULL PRIMARY KEY, flag BIT NOT NULL);
                    IF NOT EXISTS (SELECT 1 FROM dbo.cron_envio_ne WHERE nombre = 'CRON_NE')
                        INSERT INTO dbo.cron_envio_ne (nombre, flag) VALUES ('CRON_NE', 0);
                    UPDATE dbo.cron_envio_ne SET flag = 0 WHERE nombre = 'CRON_NE';
                    """);
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo preparar dbo.cron_envio_ne en la base de prueba", e);
        }
    }
}
