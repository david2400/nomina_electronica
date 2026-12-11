package com.essenza.nomina_electronica.validacion.dominio;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.essenza.nomina_electronica.registro.RegistroNomina;

/** Cada registro debe tener exactamente una fila en las secciones de encabezado. */
@Component
class SeccionesObligatorias implements ReglaValidacion {

    static final List<String> SECCIONES = List.of(
            "nel_informaciongeneral", "nel_numerosecuenciaxml", "nel_periodo", "nel_pago",
            "nel_lugargeneracionxml", "nel_trabajador", "nel_devengados", "nel_deducciones", "nel_cabezadocumento");

    @Override
    public List<String> revisar(RegistroNomina registro) {
        List<String> errores = new ArrayList<>();
        for (String seccion : SECCIONES) {
            int filas = registro.seccion(seccion).size();
            if (filas == 0) {
                errores.add("Falta la sección " + seccion + ".");
            } else if (filas > 1) {
                errores.add("La sección " + seccion + " tiene " + filas + " filas y debe tener una.");
            }
        }
        return errores;
    }
}
