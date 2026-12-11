package com.essenza.nomina_electronica.registro.infraestructura;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.essenza.nomina_electronica.registro.EstadoRegistro;
import com.essenza.nomina_electronica.registro.Registros;

/** Acceso a registro y registro_version en la base MySQL del servicio. */
@Repository
public class RegistroRepositorio {

    public record Fila(long id, String empleado, EstadoRegistro estado, int versionVigente, Integer versionEnviada,
            String huella, String contenido) {
    }

    private final JdbcClient jdbc;

    public RegistroRepositorio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Registro con su versión vigente, bloqueado para actualizar hasta el fin de la transacción. */
    public Optional<Fila> buscarParaActualizar(int anio, int mes, String empleado) {
        return jdbc.sql("""
                SELECT r.id, r.empleado, r.estado, r.version_vigente, r.version_enviada, v.huella, v.contenido
                FROM registro r
                JOIN registro_version v ON v.registro_id = r.id AND v.version = r.version_vigente
                WHERE r.anio = :anio AND r.mes = :mes AND r.empleado = :empleado
                FOR UPDATE
                """)
                .param("anio", anio).param("mes", mes).param("empleado", empleado)
                .query((rs, n) -> new Fila(rs.getLong("id"), rs.getString("empleado"),
                        EstadoRegistro.valueOf(rs.getString("estado")), rs.getInt("version_vigente"),
                        (Integer) rs.getObject("version_enviada", Integer.class), rs.getString("huella"), rs.getString("contenido")))
                .optional();
    }

    public long crear(int anio, int mes, String empleado, EstadoRegistro estado, LocalDateTime ahora) {
        KeyHolder llave = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO registro (anio, mes, empleado, estado, version_vigente, fecha_creacion, fecha_actualizacion)
                VALUES (:anio, :mes, :empleado, :estado, 1, :ahora, :ahora)
                """)
                .param("anio", anio).param("mes", mes).param("empleado", empleado)
                .param("estado", estado.name()).param("ahora", ahora)
                .update(llave, "id");
        return llave.getKey().longValue();
    }

    public void insertarVersion(long registroId, int version, String huella, String contenido, long solicitudId,
            LocalDateTime ahora) {
        jdbc.sql("""
                INSERT INTO registro_version (registro_id, version, huella, contenido, solicitud_id, fecha)
                VALUES (:id, :version, :huella, :contenido, :solicitud, :ahora)
                """)
                .param("id", registroId).param("version", version).param("huella", huella)
                .param("contenido", contenido).param("solicitud", solicitudId).param("ahora", ahora)
                .update();
    }

    public void actualizar(long registroId, EstadoRegistro estado, int versionVigente, LocalDateTime ahora) {
        jdbc.sql("""
                UPDATE registro SET estado = :estado, version_vigente = :version, fecha_actualizacion = :ahora
                WHERE id = :id
                """)
                .param("id", registroId).param("estado", estado.name()).param("version", versionVigente)
                .param("ahora", ahora)
                .update();
    }

    public List<Fila> delPeriodo(int anio, int mes) {
        return jdbc.sql("""
                SELECT r.id, r.empleado, r.estado, r.version_vigente, r.version_enviada, v.huella, v.contenido
                FROM registro r
                JOIN registro_version v ON v.registro_id = r.id AND v.version = r.version_vigente
                WHERE r.anio = :anio AND r.mes = :mes
                """)
                .param("anio", anio).param("mes", mes)
                .query((rs, n) -> new Fila(rs.getLong("id"), rs.getString("empleado"),
                        EstadoRegistro.valueOf(rs.getString("estado")), rs.getInt("version_vigente"),
                        (Integer) rs.getObject("version_enviada", Integer.class), rs.getString("huella"), rs.getString("contenido")))
                .list();
    }

    public List<String> listosDelPeriodo(int anio, int mes) {
        return jdbc.sql("SELECT empleado FROM registro WHERE anio = :anio AND mes = :mes AND estado = 'LISTO' ORDER BY empleado")
                .param("anio", anio).param("mes", mes)
                .query(String.class).list();
    }

    public boolean marcarEnviado(long registroId, int version, LocalDateTime ahora) {
        return jdbc.sql("""
                UPDATE registro SET estado = 'ENVIADO', version_enviada = :version, fecha_actualizacion = :ahora
                WHERE id = :id AND estado = 'LISTO' AND version_vigente = :version
                """)
                .param("id", registroId).param("version", version).param("ahora", ahora)
                .update() == 1;
    }

    public Optional<String> huellaDeVersion(long registroId, int version) {
        return jdbc.sql("SELECT huella FROM registro_version WHERE registro_id = :id AND version = :version")
                .param("id", registroId).param("version", version).query(String.class).optional();
    }

    /** Enviados o aceptados cuya versión vigente no es la enviada: necesitan nota de ajuste. */
    public List<String> pendientesDeAjuste(int anio, int mes) {
        return jdbc.sql("""
                SELECT empleado FROM registro
                WHERE anio = :anio AND mes = :mes AND estado IN ('ENVIADO', 'ACEPTADO')
                  AND version_enviada IS NOT NULL AND version_vigente <> version_enviada
                ORDER BY empleado
                """)
                .param("anio", anio).param("mes", mes).query(String.class).list();
    }

    public boolean marcarAjusteEnviado(long registroId, int version, LocalDateTime ahora) {
        return jdbc.sql("""
                UPDATE registro SET estado = 'ENVIADO', version_enviada = :version, fecha_actualizacion = :ahora
                WHERE id = :id AND estado IN ('ENVIADO', 'ACEPTADO') AND version_vigente = :version
                """)
                .param("id", registroId).param("version", version).param("ahora", ahora)
                .update() == 1;
    }

    public boolean marcarAceptado(long registroId, LocalDateTime ahora) {
        return jdbc.sql("""
                UPDATE registro SET estado = 'ACEPTADO', fecha_actualizacion = :ahora
                WHERE id = :id AND estado = 'ENVIADO'
                """)
                .param("id", registroId).param("ahora", ahora).update() == 1;
    }

    public boolean marcarRechazado(long registroId, LocalDateTime ahora) {
        return jdbc.sql("""
                UPDATE registro SET estado = 'RECHAZADO', fecha_actualizacion = :ahora
                WHERE id = :id AND estado = 'ENVIADO'
                """)
                .param("id", registroId).param("ahora", ahora).update() == 1;
    }

    public Optional<String> contenidoEnviado(int anio, int mes, String empleado) {
        return jdbc.sql("""
                SELECT v.contenido FROM registro r
                JOIN registro_version v ON v.registro_id = r.id AND v.version = r.version_enviada
                WHERE r.anio = :anio AND r.mes = :mes AND r.empleado = :empleado
                """).param("anio", anio).param("mes", mes).param("empleado", empleado).query(String.class).optional();
    }

    public boolean cambiarEstado(long registroId, String desde, String hacia, LocalDateTime ahora) {
        return jdbc.sql("UPDATE registro SET estado = :hacia, fecha_actualizacion = :ahora WHERE id = :id AND estado = :desde")
                .param("id", registroId).param("desde", desde).param("hacia", hacia).param("ahora", ahora).update() == 1;
    }

    public List<Registros.Enviado> eliminacionesDelPeriodo(int anio, int mes) {
        return jdbc.sql("SELECT id, empleado FROM registro WHERE anio = :anio AND mes = :mes AND estado = 'ELIMINACION_ENVIADA' ORDER BY empleado")
                .param("anio", anio).param("mes", mes)
                .query((rs, n) -> new Registros.Enviado(rs.getLong("id"), rs.getString("empleado"))).list();
    }

    public List<Registros.Enviado> enviadosDelPeriodo(int anio, int mes) {
        return jdbc.sql("SELECT id, empleado FROM registro WHERE anio = :anio AND mes = :mes AND estado = 'ENVIADO' ORDER BY empleado")
                .param("anio", anio).param("mes", mes)
                .query((rs, n) -> new Registros.Enviado(rs.getLong("id"), rs.getString("empleado"))).list();
    }

    /** Elimina un registro y sus versiones solo si nunca se publicó en NOMINAEL. */
    public boolean eliminarSiNoEnviado(long registroId) {
        return jdbc.sql("DELETE FROM registro WHERE id = :id AND estado IN ('LISTO', 'CON_OBSERVACIONES') AND version_enviada IS NULL")
                .param("id", registroId).update() == 1;
    }
}
