package com.essenza.nomina_electronica.observacion.infraestructura;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.essenza.nomina_electronica.observacion.NuevaObservacion;
import com.essenza.nomina_electronica.observacion.Observacion;
import com.essenza.nomina_electronica.observacion.TipoObservacion;

@Repository
public class ObservacionRepositorio {

    private static final int LARGO_MENSAJE = 4000;

    private final JdbcClient jdbc;

    public ObservacionRepositorio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insertar(NuevaObservacion o, LocalDateTime ahora) {
        String mensaje = o.mensaje().length() <= LARGO_MENSAJE ? o.mensaje() : o.mensaje().substring(0, LARGO_MENSAJE);
        jdbc.sql("""
                INSERT INTO observacion (solicitud_id, anio, mes, empleado, etapa, tipo, mensaje, fecha)
                VALUES (:solicitud, :anio, :mes, :empleado, :etapa, :tipo, :mensaje, :ahora)
                """)
                .param("solicitud", o.solicitudId()).param("anio", o.anio()).param("mes", o.mes())
                .param("empleado", o.empleado()).param("etapa", o.etapa()).param("tipo", o.tipo().name())
                .param("mensaje", mensaje).param("ahora", ahora)
                .update();
    }

    public List<Observacion> deSolicitud(long solicitudId) {
        return jdbc.sql("""
                SELECT id, solicitud_id, anio, mes, empleado, etapa, tipo, mensaje, fecha
                FROM observacion WHERE solicitud_id = :id ORDER BY empleado, id
                """)
                .param("id", solicitudId)
                .query((rs, n) -> {
                    Timestamp fecha = rs.getTimestamp("fecha");
                    return new Observacion(rs.getLong("id"), rs.getLong("solicitud_id"), rs.getInt("anio"),
                            rs.getInt("mes"), rs.getString("empleado"), rs.getString("etapa"),
                            TipoObservacion.valueOf(rs.getString("tipo")), rs.getString("mensaje"),
                            fecha.toLocalDateTime());
                })
                .list();
    }
}
