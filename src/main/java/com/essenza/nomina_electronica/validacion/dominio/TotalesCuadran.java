package com.essenza.nomina_electronica.validacion.dominio;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.essenza.nomina_electronica.registro.RegistroNomina;

/**
 * En nel_cabezadocumento, comprobantetotal debe ser devengadostotal menos deduccionestotal.
 * Si la resta es negativa, el procedimiento guarda el valor absoluto y agrega una nota en listanotas.
 */
@Component
class TotalesCuadran implements ReglaValidacion {

    private static final BigDecimal TOLERANCIA = new BigDecimal("0.01");

    @Override
    public List<String> revisar(RegistroNomina registro) {
        List<Map<String, String>> filas = registro.seccion("nel_cabezadocumento");
        if (filas.size() != 1) {
            return List.of();
        }
        Map<String, String> cabeza = filas.get(0);
        BigDecimal devengados = numero(cabeza.get("devengadostotal"));
        BigDecimal deducciones = numero(cabeza.get("deduccionestotal"));
        BigDecimal comprobante = numero(cabeza.get("comprobantetotal"));
        if (devengados == null || deducciones == null || comprobante == null) {
            return List.of("Los totales del documento están incompletos o no son números.");
        }
        BigDecimal esperado = devengados.subtract(deducciones);
        if (esperado.abs().subtract(comprobante).abs().compareTo(TOLERANCIA) > 0) {
            return List.of("Los totales no cuadran: devengados " + devengados + " menos deducciones " + deducciones
                    + " da " + esperado + ", pero el comprobante dice " + comprobante + ".");
        }
        if (esperado.signum() < 0 && registro.seccion("listanotas").isEmpty()) {
            return List.of("El comprobante es negativo y falta la nota que lo explica (listanotas).");
        }
        return List.of();
    }

    private static BigDecimal numero(String valor) {
        try {
            return valor == null ? null : new BigDecimal(valor);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
