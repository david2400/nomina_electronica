package com.essenza.nomina_electronica.validacion.dominio;

import java.util.List;

import org.springframework.stereotype.Component;

import com.essenza.nomina_electronica.registro.RegistroNomina;

/**
 * La DIAN exige al menos una fecha de pago (FechasPagos). Si el empleado no tiene transferencia,
 * pago de tesorería ni DaviPlata en el mes, el documento sería rechazado; pasa con liquidaciones
 * que todavía no se han pagado.
 */
@Component
class FechaDePago implements ReglaValidacion {

    @Override
    public List<String> revisar(RegistroNomina registro) {
        if (registro.seccion("listafechapago").isEmpty()) {
            return List.of("No hay fecha de pago: el empleado no tiene transferencia, pago de tesorería ni DaviPlata en el mes.");
        }
        return List.of();
    }
}
