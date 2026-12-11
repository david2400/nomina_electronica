package com.essenza.nomina_electronica.parametrizacion.infraestructura;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** parametrizacion_concepto y parametrizacion_parametro en la base MySQL del servicio. */
@Repository
public class ParametrizacionRepositorio {

    /** Una fila de cualquiera de las dos tablas. En parámetros, llave = clave y valor = valor. */
    public record Fila(long id, String llave, String destino, String subtipo, BigDecimal porcentaje, String valor,
            int desde, Integer hasta, String motivo, String autor, LocalDateTime fecha, String cerradaPor,
            LocalDateTime fechaCierre, String anuladaPor, LocalDateTime fechaAnulacion) {
    }

    private final JdbcClient jdbc;

    public ParametrizacionRepositorio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Fila> conceptosVigentes(int periodo) {
        return conceptos("WHERE anulada_por IS NULL AND desde <= :p AND (hasta IS NULL OR hasta >= :p) ORDER BY concepto", periodo);
    }

    public List<Fila> parametrosVigentes(int periodo) {
        return parametros("WHERE anulada_por IS NULL AND desde <= :p AND (hasta IS NULL OR hasta >= :p) ORDER BY clave", periodo);
    }

    public List<Fila> historialConcepto(int concepto) {
        return conceptos("WHERE concepto = :p ORDER BY desde, id", concepto);
    }

    public List<Fila> historialParametro(String clave) {
        return jdbc.sql("SELECT * FROM parametrizacion_parametro WHERE clave = :c ORDER BY desde, id")
                .param("c", clave).query((rs, n) -> filaParametro(rs)).list();
    }

    /** Reglas del concepto que siguen abiertas en {@code periodo} o empiezan después, bloqueadas hasta el commit. */
    public List<Fila> conceptoDesdeParaActualizar(int concepto, int periodo) {
        return jdbc.sql("""
                SELECT * FROM parametrizacion_concepto
                WHERE concepto = :c AND anulada_por IS NULL AND (hasta IS NULL OR hasta >= :p) ORDER BY desde FOR UPDATE
                """).param("c", concepto).param("p", periodo).query((rs, n) -> filaConcepto(rs)).list();
    }

    public List<Fila> parametroDesdeParaActualizar(String clave, int periodo) {
        return jdbc.sql("""
                SELECT * FROM parametrizacion_parametro
                WHERE clave = :c AND anulada_por IS NULL AND (hasta IS NULL OR hasta >= :p) ORDER BY desde FOR UPDATE
                """).param("c", clave).param("p", periodo).query((rs, n) -> filaParametro(rs)).list();
    }

    public void cerrarConcepto(long id, int hasta, String autor, LocalDateTime ahora) {
        cerrar("parametrizacion_concepto", id, hasta, autor, ahora);
    }

    public void cerrarParametro(long id, int hasta, String autor, LocalDateTime ahora) {
        cerrar("parametrizacion_parametro", id, hasta, autor, ahora);
    }

    public void insertarConcepto(int concepto, String destino, String subtipo, BigDecimal porcentaje, int desde,
            String motivo, String autor, LocalDateTime ahora) {
        jdbc.sql("""
                INSERT INTO parametrizacion_concepto (concepto, destino, subtipo, porcentaje, desde, motivo, autor, fecha)
                VALUES (:concepto, :destino, :subtipo, :porcentaje, :desde, :motivo, :autor, :ahora)
                """)
                .param("concepto", concepto).param("destino", destino).param("subtipo", subtipo)
                .param("porcentaje", porcentaje).param("desde", desde).param("motivo", motivo)
                .param("autor", autor).param("ahora", ahora).update();
    }

    public void insertarParametro(String clave, String valor, int desde, String motivo, String autor,
            LocalDateTime ahora) {
        jdbc.sql("""
                INSERT INTO parametrizacion_parametro (clave, valor, desde, motivo, autor, fecha)
                VALUES (:clave, :valor, :desde, :motivo, :autor, :ahora)
                """)
                .param("clave", clave).param("valor", valor).param("desde", desde).param("motivo", motivo)
                .param("autor", autor).param("ahora", ahora).update();
    }

    public void anularConcepto(long id, String autor, LocalDateTime ahora) {
        anular("parametrizacion_concepto", id, autor, ahora);
    }

    public void anularParametro(long id, String autor, LocalDateTime ahora) {
        anular("parametrizacion_parametro", id, autor, ahora);
    }

    private void anular(String tabla, long id, String autor, LocalDateTime ahora) {
        jdbc.sql("UPDATE " + tabla + " SET anulada_por = :autor, fecha_anulacion = :ahora WHERE id = :id")
                .param("id", id).param("autor", autor).param("ahora", ahora).update();
    }

    private void cerrar(String tabla, long id, int hasta, String autor, LocalDateTime ahora) {
        jdbc.sql("UPDATE " + tabla + " SET hasta = :hasta, cerrada_por = :autor, fecha_cierre = :ahora WHERE id = :id")
                .param("id", id).param("hasta", hasta).param("autor", autor).param("ahora", ahora).update();
    }

    private List<Fila> conceptos(String donde, int p) {
        return jdbc.sql("SELECT * FROM parametrizacion_concepto " + donde).param("p", p)
                .query((rs, n) -> filaConcepto(rs)).list();
    }

    private List<Fila> parametros(String donde, int p) {
        return jdbc.sql("SELECT * FROM parametrizacion_parametro " + donde).param("p", p)
                .query((rs, n) -> filaParametro(rs)).list();
    }

    private static Fila filaConcepto(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Fila(rs.getLong("id"), String.valueOf(rs.getInt("concepto")), rs.getString("destino"),
                rs.getString("subtipo"), rs.getBigDecimal("porcentaje"), null, rs.getInt("desde"),
                (Integer) rs.getObject("hasta", Integer.class), rs.getString("motivo"), rs.getString("autor"),
                rs.getObject("fecha", LocalDateTime.class), rs.getString("cerrada_por"),
                rs.getObject("fecha_cierre", LocalDateTime.class), rs.getString("anulada_por"),
                rs.getObject("fecha_anulacion", LocalDateTime.class));
    }

    private static Fila filaParametro(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Fila(rs.getLong("id"), rs.getString("clave"), null, null, null, rs.getString("valor"),
                rs.getInt("desde"), (Integer) rs.getObject("hasta", Integer.class), rs.getString("motivo"),
                rs.getString("autor"), rs.getObject("fecha", LocalDateTime.class), rs.getString("cerrada_por"),
                rs.getObject("fecha_cierre", LocalDateTime.class), rs.getString("anulada_por"),
                rs.getObject("fecha_anulacion", LocalDateTime.class));
    }
}
