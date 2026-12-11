package com.essenza.nomina_electronica.registro;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Lo que el resto del servicio puede hacer con los registros de nómina electrónica. */
public interface Registros {

    /**
     * Guarda el registro calculado. Si no cambió no hace nada; si cambió y no se ha enviado
     * guarda una versión nueva; si ya se envió guarda la versión nueva como ajuste pendiente
     * (sin tocar lo enviado) y devuelve las diferencias.
     *
     * @param conObservaciones true si la revisión encontró errores: queda CON_OBSERVACIONES
     */
    ResultadoGuardado guardar(RegistroNomina registro, long solicitudId, boolean conObservaciones);

    /**
     * Elimina los registros del periodo, no enviados, de empleados que ya no están en {@code vigentes}.
     * Devuelve los empleados eliminados.
     */
    Collection<String> eliminarNoEnviadosFuera(int anio, int mes, Collection<String> vigentes);

    Optional<RegistroVigente> vigente(int anio, int mes, String empleado);

    /** Empleados del periodo con registro LISTO para enviar, en orden de código. */
    List<String> listosDelPeriodo(int anio, int mes);

    /**
     * Marca el registro como ENVIADO con su versión vigente. Solo aplica si sigue LISTO y en esa
     * versión; devuelve false si alguien lo cambió entre tanto.
     */
    boolean marcarEnviado(long registroId, int version);

    /** Empleados del periodo enviados o aceptados que cambiaron y necesitan nota de ajuste. */
    List<String> pendientesDeAjuste(int anio, int mes);

    /** Registra que se publicó la nota de ajuste con esa versión: queda ENVIADO esperando a la DIAN. */
    boolean marcarAjusteEnviado(long registroId, int version);

    /** Pasa un registro ENVIADO a ACEPTADO (la DIAN respondió 200). */
    boolean marcarAceptado(long registroId);

    /** Pasa un registro ENVIADO a RECHAZADO (la DIAN respondió con otro código). */
    boolean marcarRechazado(long registroId);

    /** Registros del periodo en estado ENVIADO (esperando respuesta de la DIAN), en orden de código. */
    List<Enviado> enviadosDelPeriodo(int anio, int mes);

    record Enviado(long id, String empleado) {
    }

    /**
     * @param versionEnviada última versión publicada en NOMINAEL (null si nunca se envió)
     */
    record RegistroVigente(long id, EstadoRegistro estado, int version, Integer versionEnviada,
            RegistroNomina contenido) {

        /** Ya se envió y la versión vigente es otra: hay que enviar una nota de ajuste. */
        public boolean requiereAjuste() {
            return estado.bloqueado() && versionEnviada != null && versionEnviada != version;
        }
    }
}
