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
        SIN_RESPUESTA_ACEPTADA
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
}
