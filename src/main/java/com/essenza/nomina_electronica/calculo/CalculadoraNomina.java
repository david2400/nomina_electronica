package com.essenza.nomina_electronica.calculo;

import java.util.List;

import com.essenza.nomina_electronica.registro.RegistroNomina;

/** Calcula la nómina electrónica a partir de la nómina liquidada en NOMINA2. */
public interface CalculadoraNomina {

    /** Empleados con nómina activa en el periodo: el universo de una solicitud masiva. */
    List<String> empleadosDelPeriodo(int anio, int mes);

    /**
     * Calcula el registro completo de un empleado.
     *
     * @throws ErrorCalculoException si faltan datos o hay un concepto que no se sabe clasificar;
     *                               el empleado queda con observación y los demás siguen
     */
    RegistroNomina calcular(int anio, int mes, String empleado);
}
