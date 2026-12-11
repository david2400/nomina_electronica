package com.essenza.nomina_electronica.envio;

import java.util.Optional;

import com.essenza.nomina_electronica.registro.RegistroNomina;

/** Lo que ya está en NOMINAEL para un empleado y periodo, leído como registro de nómina. Solo lectura. */
public interface RegistrosPublicados {

    /**
     * Registro original (sin nota de ajuste) con código YYYYMM + empleado.
     * Vacío si ese código no está en nel_informaciongeneral.
     */
    Optional<RegistroNomina> leer(int anio, int mes, String empleado);
}
