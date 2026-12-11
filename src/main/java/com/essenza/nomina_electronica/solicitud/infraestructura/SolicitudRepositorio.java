package com.essenza.nomina_electronica.solicitud.infraestructura;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.essenza.nomina_electronica.solicitud.TipoSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.EmpleadoSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.EstadoEmpleado;
import com.essenza.nomina_electronica.solicitud.dominio.EstadoSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.NuevaSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.Solicitud;

/**
 * Acceso a solicitud y solicitud_empleado en la base MySQL del servicio.
 * Cada cambio de estado es un solo UPDATE con la condición del estado esperado, para que dos
 * hilos o dos instancias nunca tomen la misma solicitud.
 */
@Repository
public class SolicitudRepositorio {

    private static final int LARGO_MENSAJE_ERROR = 2000;
    private static final int LARGO_MENSAJE_EMPLEADO = 1000;
    private static final int LARGO_ETAPA = 100;

    private static final String COLUMNAS = """
            id, anio, mes, tipo, estado, solicitante, total, procesados, con_errores, etapa,
            mensaje_error, fecha_creacion, fecha_inicio, fecha_fin, ultimo_avance
            """;

    private final JdbcClient jdbc;
    private final JdbcTemplate jdbcTemplate;

    public SolicitudRepositorio(JdbcClient jdbc, JdbcTemplate jdbcTemplate) {
        this.jdbc = jdbc;
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<Solicitud> buscar(long id) {
        return jdbc.sql("SELECT " + COLUMNAS + " FROM solicitud WHERE id = :id")
                .param("id", id)
                .query(SolicitudRepositorio::mapear)
                .optional();
    }

    public Optional<Solicitud> activa() {
        return jdbc.sql("SELECT " + COLUMNAS + " FROM solicitud WHERE activa = 1")
                .query(SolicitudRepositorio::mapear)
                .optional();
    }

    public List<Solicitud> recientes(int limite) {
        return jdbc.sql("SELECT " + COLUMNAS + " FROM solicitud ORDER BY id DESC LIMIT :limite")
                .param("limite", limite)
                .query(SolicitudRepositorio::mapear)
                .list();
    }

    /**
     * Bloquea la fila 'crear_solicitud' de la tabla turno hasta el fin de la transacción, para
     * que dos peticiones simultáneas creen solicitudes una detrás de otra y no choquen en el
     * índice único (evita bloqueos mutuos entre ellas). Debe llamarse dentro de una transacción.
     */
    public void bloquearCreacion() {
        boolean tomado = jdbc.sql("SELECT nombre FROM turno WHERE nombre = 'crear_solicitud' FOR UPDATE")
                .query(String.class)
                .optional()
                .isPresent();
        if (!tomado) {
            throw new IllegalStateException("Falta la fila 'crear_solicitud' en la tabla turno.");
        }
    }

    /**
     * Guarda la solicitud y sus empleados. Si ya hay una activa, el índice único
     * ux_solicitud_una_activa hace fallar el INSERT con DuplicateKeyException.
     */
    public long insertar(NuevaSolicitud nueva, LocalDateTime ahora) {
        KeyHolder llave = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO solicitud (anio, mes, tipo, estado, activa, solicitante, total, fecha_creacion)
                VALUES (:anio, :mes, :tipo, 'PENDIENTE', 1, :solicitante, :total, :ahora)
                """)
                .param("anio", nueva.anio())
                .param("mes", nueva.mes())
                .param("tipo", nueva.tipo().name())
                .param("solicitante", nueva.solicitante())
                .param("total", nueva.empleados().size())
                .param("ahora", ahora)
                .update(llave, "id");
        long id = llave.getKey().longValue();
        insertarEmpleados(id, nueva.empleados());
        return id;
    }

    /**
     * Pasa la solicitud pendiente a EN_PROCESO. Devuelve su id si la tomó.
     * Solo puede haber una solicitud activa, así que la pendiente es siempre la activa.
     */
    public Optional<Long> tomarPendiente(LocalDateTime ahora) {
        int tomadas = jdbc.sql("""
                UPDATE solicitud
                SET estado = 'EN_PROCESO', fecha_inicio = :ahora, ultimo_avance = :ahora
                WHERE activa = 1 AND estado = 'PENDIENTE'
                """)
                .param("ahora", ahora)
                .update();
        return tomadas == 1 ? idActiva() : Optional.empty();
    }

    /**
     * Toma una solicitud EN_PROCESO que no avanza desde antes de {@code limite} (por ejemplo,
     * porque el servicio se reinició). Devuelve su id si la tomó.
     */
    public Optional<Long> tomarInterrumpida(LocalDateTime ahora, LocalDateTime limite) {
        int tomadas = jdbc.sql("""
                UPDATE solicitud
                SET ultimo_avance = :ahora
                WHERE activa = 1 AND estado = 'EN_PROCESO' AND ultimo_avance < :limite
                """)
                .param("ahora", ahora)
                .param("limite", limite)
                .update();
        return tomadas == 1 ? idActiva() : Optional.empty();
    }

    private Optional<Long> idActiva() {
        return jdbc.sql("SELECT id FROM solicitud WHERE activa = 1")
                .query(Long.class)
                .optional();
    }

    public List<String> empleadosPendientes(long id) {
        return jdbc.sql("""
                SELECT empleado FROM solicitud_empleado
                WHERE solicitud_id = :id AND estado = 'PENDIENTE'
                ORDER BY empleado
                """)
                .param("id", id)
                .query(String.class)
                .list();
    }

    public List<EmpleadoSolicitud> empleados(long id) {
        return jdbc.sql("""
                SELECT empleado, estado, mensaje, fecha_fin FROM solicitud_empleado
                WHERE solicitud_id = :id
                ORDER BY empleado
                """)
                .param("id", id)
                .query((rs, n) -> new EmpleadoSolicitud(
                        rs.getString("empleado"),
                        EstadoEmpleado.valueOf(rs.getString("estado")),
                        rs.getString("mensaje"),
                        fecha(rs, "fecha_fin")))
                .list();
    }

    /** Fija el total de una masiva o un envío en proceso que aún no tiene empleados. Devuelve false si no aplica. */
    public boolean definirTotal(long id, int total, LocalDateTime ahora) {
        return jdbc.sql("""
                UPDATE solicitud SET total = :total, ultimo_avance = :ahora
                WHERE id = :id AND estado = 'EN_PROCESO' AND tipo IN ('MASIVA', 'ENVIO') AND total = 0
                  AND NOT EXISTS (SELECT 1 FROM solicitud_empleado WHERE solicitud_id = :id)
                """)
                .param("id", id)
                .param("total", total)
                .param("ahora", ahora)
                .update() == 1;
    }

    public void insertarEmpleados(long id, Collection<String> empleados) {
        if (empleados.isEmpty()) {
            return;
        }
        List<Object[]> filas = empleados.stream().map(e -> new Object[] { id, e }).toList();
        jdbcTemplate.batchUpdate(
                "INSERT INTO solicitud_empleado (solicitud_id, empleado) VALUES (?, ?)", filas);
    }

    public boolean cambiarEtapa(long id, String etapa, LocalDateTime ahora) {
        return jdbc.sql("""
                UPDATE solicitud SET etapa = :etapa, ultimo_avance = :ahora
                WHERE id = :id AND estado = 'EN_PROCESO'
                """)
                .param("id", id)
                .param("etapa", recortar(etapa, LARGO_ETAPA))
                .param("ahora", ahora)
                .update() == 1;
    }

    /** Marca el empleado como terminado si estaba pendiente. Devuelve false si ya estaba terminado. */
    public boolean terminarEmpleado(long id, String empleado, EstadoEmpleado estado, String mensaje,
            LocalDateTime ahora) {
        return jdbc.sql("""
                UPDATE solicitud_empleado SET estado = :estado, mensaje = :mensaje, fecha_fin = :ahora
                WHERE solicitud_id = :id AND empleado = :empleado AND estado = 'PENDIENTE'
                """)
                .param("id", id)
                .param("empleado", empleado)
                .param("estado", estado.name())
                .param("mensaje", recortar(mensaje, LARGO_MENSAJE_EMPLEADO))
                .param("ahora", ahora)
                .update() == 1;
    }

    public boolean existeEmpleado(long id, String empleado) {
        return jdbc.sql("SELECT COUNT(*) FROM solicitud_empleado WHERE solicitud_id = :id AND empleado = :empleado")
                .param("id", id)
                .param("empleado", empleado)
                .query(Integer.class)
                .single() > 0;
    }

    public void sumarAvance(long id, int procesados, int conErrores, LocalDateTime ahora) {
        jdbc.sql("""
                UPDATE solicitud
                SET procesados = procesados + :procesados, con_errores = con_errores + :conErrores,
                    ultimo_avance = :ahora
                WHERE id = :id AND estado = 'EN_PROCESO'
                """)
                .param("id", id)
                .param("procesados", procesados)
                .param("conErrores", conErrores)
                .param("ahora", ahora)
                .update();
    }

    public void tocarAvance(long id, LocalDateTime ahora) {
        jdbc.sql("UPDATE solicitud SET ultimo_avance = :ahora WHERE id = :id AND estado = 'EN_PROCESO'")
                .param("id", id)
                .param("ahora", ahora)
                .update();
    }

    /** Marca como error los empleados que quedaron pendientes al terminar. Devuelve cuántos. */
    public int cerrarEmpleadosPendientes(long id, String mensaje, LocalDateTime ahora) {
        return jdbc.sql("""
                UPDATE solicitud_empleado SET estado = 'CON_ERRORES', mensaje = :mensaje, fecha_fin = :ahora
                WHERE solicitud_id = :id AND estado = 'PENDIENTE'
                """)
                .param("id", id)
                .param("mensaje", recortar(mensaje, LARGO_MENSAJE_EMPLEADO))
                .param("ahora", ahora)
                .update();
    }

    public boolean terminar(long id, LocalDateTime ahora) {
        return jdbc.sql("""
                UPDATE solicitud
                SET estado = CASE WHEN con_errores > 0 THEN 'TERMINADA_CON_ERRORES' ELSE 'TERMINADA' END,
                    activa = NULL, etapa = NULL, fecha_fin = :ahora, ultimo_avance = :ahora
                WHERE id = :id AND estado = 'EN_PROCESO'
                """)
                .param("id", id)
                .param("ahora", ahora)
                .update() == 1;
    }

    public boolean fallar(long id, String mensaje, LocalDateTime ahora) {
        return jdbc.sql("""
                UPDATE solicitud
                SET estado = 'FALLIDA', activa = NULL, mensaje_error = :mensaje,
                    fecha_fin = :ahora, ultimo_avance = :ahora
                WHERE id = :id AND estado IN ('PENDIENTE', 'EN_PROCESO')
                """)
                .param("id", id)
                .param("mensaje", recortar(mensaje, LARGO_MENSAJE_ERROR))
                .param("ahora", ahora)
                .update() == 1;
    }

    private static Solicitud mapear(ResultSet rs, int fila) throws SQLException {
        return new Solicitud(
                rs.getLong("id"),
                rs.getInt("anio"),
                rs.getInt("mes"),
                TipoSolicitud.valueOf(rs.getString("tipo")),
                EstadoSolicitud.valueOf(rs.getString("estado")),
                rs.getString("solicitante"),
                rs.getInt("total"),
                rs.getInt("procesados"),
                rs.getInt("con_errores"),
                rs.getString("etapa"),
                rs.getString("mensaje_error"),
                fecha(rs, "fecha_creacion"),
                fecha(rs, "fecha_inicio"),
                fecha(rs, "fecha_fin"),
                fecha(rs, "ultimo_avance"));
    }

    private static LocalDateTime fecha(ResultSet rs, String columna) throws SQLException {
        Timestamp ts = rs.getTimestamp(columna);
        return ts == null ? null : ts.toLocalDateTime();
    }

    private static String recortar(String texto, int largo) {
        if (texto == null) {
            return null;
        }
        return texto.length() <= largo ? texto : texto.substring(0, largo);
    }
}
