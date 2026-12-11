package db.migration.servicio;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Nota de eliminación: agrega el tipo de solicitud ELIMINACION y los estados ELIMINACION_ENVIADA y ELIMINADO
 * a los CHECK de las tablas. Es una migración en Java porque MySQL 5.7 no hace cumplir los CHECK ni permite
 * DROP CHECK: ahí no hay nada que cambiar. Desde MySQL 8.0.16 sí se cumplen y se reemplazan.
 */
public class V3__estados_de_eliminacion extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws SQLException {
        Connection conexion = context.getConnection();
        DatabaseMetaData datos = conexion.getMetaData();
        if (!cumpleChecks(datos.getDatabaseProductName(), datos.getDatabaseProductVersion())) {
            return;
        }
        try (Statement sql = conexion.createStatement()) {
            sql.execute("ALTER TABLE registro DROP CHECK ck_registro_estado");
            sql.execute("ALTER TABLE registro ADD CONSTRAINT ck_registro_estado CHECK (estado IN "
                    + "('LISTO', 'CON_OBSERVACIONES', 'ENVIADO', 'ACEPTADO', 'RECHAZADO', 'ELIMINACION_ENVIADA', 'ELIMINADO'))");
            sql.execute("ALTER TABLE solicitud DROP CHECK ck_solicitud_tipo");
            sql.execute("ALTER TABLE solicitud ADD CONSTRAINT ck_solicitud_tipo CHECK (tipo IN "
                    + "('INDIVIDUAL', 'MASIVA', 'ENVIO', 'ELIMINACION'))");
        }
    }

    /** true en MySQL 8.0.16 o superior, que hace cumplir los CHECK. */
    static boolean cumpleChecks(String producto, String version) {
        if (producto == null || !producto.toLowerCase().contains("mysql") || version == null
                || version.toLowerCase().contains("mariadb")) {
            return false;
        }
        String[] partes = version.split("[^0-9]+");
        if (partes.length < 3) {
            return false;
        }
        int mayor = Integer.parseInt(partes[0]);
        int menor = Integer.parseInt(partes[1]);
        int parche = Integer.parseInt(partes[2]);
        return mayor > 8 || (mayor == 8 && (menor > 0 || parche >= 16));
    }
}
