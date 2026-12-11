package com.essenza.nomina_electronica.envio.infraestructura.nominael;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.essenza.nomina_electronica.envio.ConectorDispapeles;

@Component
class ConectorDispapelesNominael implements ConectorDispapeles {

    private final JdbcClient nominael;

    ConectorDispapelesNominael(@Qualifier(NominaelDataSourceConfig.NOMINAEL) JdbcClient nominael) {
        this.nominael = nominael;
    }

    @Override
    public void apagar() {
        cambiar(0);
    }

    @Override
    public void activar() {
        cambiar(1);
    }

    private void cambiar(int flag) {
        int filas = nominael.sql("UPDATE dbo.cron_envio_ne SET flag = :flag WHERE nombre = 'CRON_NE'")
                .param("flag", flag).update();
        if (filas != 1) {
            throw new IllegalStateException("No existe la fila CRON_NE en dbo.cron_envio_ne de NOMINAEL.");
        }
    }
}
