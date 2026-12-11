package com.essenza.nomina_electronica.orquestacion.aplicacion;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import com.essenza.nomina_electronica.calculo.CalculadoraNomina;
import com.essenza.nomina_electronica.calculo.ErrorCalculoException;
import com.essenza.nomina_electronica.envio.RegistrosPublicados;
import com.essenza.nomina_electronica.registro.RegistroNomina;

/**
 * Compara el cálculo del servicio con lo que el procedimiento ya dejó en NOMINAEL. No guarda nada:
 * sirve para comprobar, con meses reales, que la copia del procedimiento da lo mismo.
 */
@Service
public class ServicioComparacion {

    public static final int LIMITE_MAXIMO = 500;

    public enum Resultado {
        IGUAL, DIFERENTE, NO_ESTA_EN_NOMINAEL, ERROR_CALCULO
    }

    /** diferencias: sección → qué cambió (vacío si es IGUAL). */
    public record ComparacionEmpleado(String empleado, Resultado resultado, Map<String, String> diferencias,
            String mensaje) {
    }

    /**
     * Resumen de una muestra del mes. detalle trae solo los empleados que no dieron igual;
     * seccionesConDiferencias cuenta en cuántos empleados difiere cada sección.
     */
    public record ComparacionPeriodo(int anio, int mes, int empleadosDelPeriodo, int comparados, int iguales,
            int diferentes, int noEstanEnNominael, int conErrorDeCalculo, Map<String, Integer> seccionesConDiferencias,
            List<ComparacionEmpleado> detalle) {
    }

    private final ObjectProvider<CalculadoraNomina> calculadora;
    private final RegistrosPublicados publicados;

    ServicioComparacion(ObjectProvider<CalculadoraNomina> calculadora, RegistrosPublicados publicados) {
        this.calculadora = calculadora;
        this.publicados = publicados;
    }

    public ComparacionEmpleado comparar(int anio, int mes, String empleado) {
        validar(anio, mes);
        RegistroNomina calculado;
        try {
            calculado = calc().calcular(anio, mes, empleado);
        } catch (ErrorCalculoException e) {
            return new ComparacionEmpleado(empleado, Resultado.ERROR_CALCULO, Map.of(), e.getMessage());
        }
        return publicados.leer(anio, mes, empleado)
                .map(enviado -> {
                    Map<String, String> diferencias = calculado.diferenciasCon(enviado);
                    return new ComparacionEmpleado(empleado, diferencias.isEmpty() ? Resultado.IGUAL : Resultado.DIFERENTE,
                            diferencias, null);
                })
                .orElseGet(() -> new ComparacionEmpleado(empleado, Resultado.NO_ESTA_EN_NOMINAEL, Map.of(),
                        "El procedimiento no generó este empleado en el periodo."));
    }

    /** Compara los primeros {@code limite} empleados del periodo (en orden de código). */
    public ComparacionPeriodo compararMuestra(int anio, int mes, int limite) {
        validar(anio, mes);
        if (limite < 1 || limite > LIMITE_MAXIMO) {
            throw new IllegalArgumentException("El límite debe estar entre 1 y " + LIMITE_MAXIMO + ".");
        }
        List<String> universo = calc().empleadosDelPeriodo(anio, mes);
        int iguales = 0, diferentes = 0, noEstan = 0, conError = 0;
        Map<String, Integer> porSeccion = new TreeMap<>();
        List<ComparacionEmpleado> detalle = new ArrayList<>();
        List<String> muestra = universo.subList(0, Math.min(limite, universo.size()));
        for (String empleado : muestra) {
            ComparacionEmpleado c = comparar(anio, mes, empleado);
            switch (c.resultado()) {
                case IGUAL -> iguales++;
                case DIFERENTE -> diferentes++;
                case NO_ESTA_EN_NOMINAEL -> noEstan++;
                case ERROR_CALCULO -> conError++;
            }
            c.diferencias().keySet().forEach(s -> porSeccion.merge(s, 1, Integer::sum));
            if (c.resultado() != Resultado.IGUAL) {
                detalle.add(c);
            }
        }
        return new ComparacionPeriodo(anio, mes, universo.size(), muestra.size(), iguales, diferentes, noEstan, conError,
                porSeccion, detalle);
    }

    private CalculadoraNomina calc() {
        CalculadoraNomina c = calculadora.getIfAvailable();
        if (c == null) {
            throw new IllegalStateException("Todavía no hay cálculo configurado en el servicio.");
        }
        return c;
    }

    private static void validar(int anio, int mes) {
        if (anio < 2020 || anio > 2100 || mes < 1 || mes > 12) {
            throw new IllegalArgumentException("Año o mes fuera de rango.");
        }
    }
}
