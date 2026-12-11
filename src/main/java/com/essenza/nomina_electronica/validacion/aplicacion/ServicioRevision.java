package com.essenza.nomina_electronica.validacion.aplicacion;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.essenza.nomina_electronica.registro.RegistroNomina;
import com.essenza.nomina_electronica.validacion.RevisionRegistros;
import com.essenza.nomina_electronica.validacion.dominio.ReglaValidacion;

@Service
class ServicioRevision implements RevisionRegistros {

    private final List<ReglaValidacion> reglas;

    ServicioRevision(List<ReglaValidacion> reglas) {
        this.reglas = reglas;
    }

    @Override
    public List<String> revisar(RegistroNomina registro) {
        List<String> errores = new ArrayList<>();
        for (ReglaValidacion regla : reglas) {
            errores.addAll(regla.revisar(registro));
        }
        return errores;
    }
}
