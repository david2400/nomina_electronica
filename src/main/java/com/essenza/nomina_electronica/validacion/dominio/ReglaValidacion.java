package com.essenza.nomina_electronica.validacion.dominio;

import java.util.List;

import com.essenza.nomina_electronica.registro.RegistroNomina;

/**
 * Una regla de revisión. Para agregar una regla basta crear otra clase {@code @Component}
 * que implemente esta interfaz; el servicio las corre todas.
 */
public interface ReglaValidacion {

    List<String> revisar(RegistroNomina registro);
}
