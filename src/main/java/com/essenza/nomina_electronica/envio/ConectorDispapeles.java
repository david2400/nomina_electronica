package com.essenza.nomina_electronica.envio;

/**
 * Flag de NOMINAEL.dbo.cron_envio_ne (fila CRON_NE). Una tarea programada de PHP lo revisa: con 1
 * ejecuta el conector de Dispapeles, que envía a la DIAN lo que haya en las tablas nel_*; con 0 no hace nada.
 */
public interface ConectorDispapeles {

    /** Pone el flag en 0, como el procedimiento al empezar, para que no se envíe nada a medio escribir. */
    void apagar();

    /** Pone el flag en 1: la próxima ejecución de la tarea programada envía a Dispapeles. */
    void activar();
}
