package com.essenza.nomina_electronica.validacion.dominio;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.essenza.nomina_electronica.registro.RegistroNomina;

/**
 * El código de nómina debe empezar por el año y el mes con dos dígitos (por ejemplo 202605...).
 * Error conocido del procedimiento actual: con el mes de un dígito se generan códigos que chocan entre periodos.
 */
@Component
class CodigoNominaDelPeriodo implements ReglaValidacion {

    @Override
    public List<String> revisar(RegistroNomina registro) {
        List<Map<String, String>> filas = registro.seccion("nel_informaciongeneral");
        if (filas.size() != 1) {
            return List.of(); // lo reporta SeccionesObligatorias
        }
        String codigo = filas.get(0).get("cod_numero_nomina");
        String prefijo = String.format("%04d%02d", registro.anio(), registro.mes());
        if (codigo == null || !codigo.startsWith(prefijo)) {
            return List.of("El código de nómina " + codigo + " no empieza por " + prefijo + ".");
        }
        return List.of();
    }
}
