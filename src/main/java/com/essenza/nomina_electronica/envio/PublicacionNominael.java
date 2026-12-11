package com.essenza.nomina_electronica.envio;

import java.util.Map;

import com.essenza.nomina_electronica.registro.RegistroNomina;

/** Escritura de un registro en las tablas nel_* de NOMINAEL, de donde lo toma el conector de Dispapeles. */
public interface PublicacionNominael {

    enum Resultado {
        /** Se insertó completo. */
        PUBLICADO,
        /** Ya estaba en NOMINAEL con el mismo contenido (por ejemplo, un envío anterior que se cortó). */
        YA_ESTABA_IGUAL,
        /** Ya había un documento con ese código y es distinto: no se toca, requiere revisión. */
        YA_ESTABA_DIFERENTE,
        /**
         * Nota de ajuste: el documento anterior no tiene respuesta 200 en nel_respuestaenvio (sin CUNE),
         * así que todavía no se puede reemplazar.
         */
        SIN_RESPUESTA_ACEPTADA,
        /**
         * Reemplazo de un rechazado: el último documento publicado no tiene respuesta de rechazo (no ha
         * respondido la DIAN, o lo aceptó), así que no se toca.
         */
        NO_ESTA_RECHAZADO
    }

    /** diferencias: tabla → qué cambia frente a lo que ya estaba (solo con YA_ESTABA_DIFERENTE). */
    record Publicacion(Resultado resultado, Map<String, String> diferencias) {
    }

    /**
     * Inserta el registro original (documento soporte, sin nota de ajuste) en una sola transacción de
     * NOMINAEL: queda completo o no queda nada. Agrega lo que el cálculo deja para el envío: fechagen,
     * horagen y el tipo de documento.
     */
    Publicacion publicar(RegistroNomina registro);

    /**
     * Publica el registro como nota de ajuste de reemplazo (tipo de nota 1), como el procedimiento con
     * TIPO_NOTA_DOCUMENTO = 1: código del documento original + "1", tipo de documento de la nota, y
     * nel_nominaamodificar con el número y el CUNE del documento original. Necesita que el original
     * tenga respuesta 200 de la DIAN.
     */
    Publicacion publicarAjuste(RegistroNomina registro);

    /**
     * Reenvío de un documento que la DIAN rechazó, ya corregido: en una sola transacción borra de NOMINAEL
     * el último documento publicado (las tablas nel_* y su respuesta en nel_respuestaenvio) y lo vuelve a
     * insertar con el mismo código. Si ese documento era la nota de ajuste, se reinserta como nota de ajuste.
     * Solo lo hace si ese documento tiene respuesta y ninguna es 200.
     */
    Publicacion reemplazarRechazado(RegistroNomina registro);

    /**
     * Publica la nota de eliminación (tipo de nota 2) del documento aceptado, como el procedimiento con
     * TIPO_NOTA_DOCUMENTO = 2: documento completo con el código del original + "2", tipo de documento de la
     * nota y tiponotadocumento = 2, con el contenido del último documento publicado. Igual que el
     * procedimiento, no agrega nel_nominaamodificar.
     *
     * @param enviado contenido de la última versión publicada, con el código del documento original
     */
    Publicacion publicarEliminacion(RegistroNomina enviado);
}
