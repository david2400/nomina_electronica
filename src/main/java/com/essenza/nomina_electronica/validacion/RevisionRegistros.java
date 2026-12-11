package com.essenza.nomina_electronica.validacion;

import java.util.List;

import com.essenza.nomina_electronica.registro.RegistroNomina;

/** Revisa un registro antes de permitir su envío. */
public interface RevisionRegistros {

    /** Mensajes de cada regla que no se cumple. Vacío si el registro está bien. */
    List<String> revisar(RegistroNomina registro);
}
