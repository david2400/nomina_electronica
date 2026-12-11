package com.essenza.nomina_electronica.calculo.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.essenza.nomina_electronica.registro.RegistroNomina;

class ArmadorRegistroTest {

    @Test
    void sumaTodasLasSeccionesYTomaNullComoCero() {
        RegistroNomina r = base()
                .agregar("nel_transporte", Map.of("auxiliotransporte", new BigDecimal("200000.00")))
                .agregar("nel_cesantias", Map.of("pago", 100, "pagointereses", new BigDecimal("12.50")))
                .agregar("nel_salud", Map.of("deduccion", 80000))
                .agregar("nel_fondosp", Map.of("deduccionsp", 1000, "deduccionsub", 500))
                .armar(2026, 11, "101", "202611101");

        assertThat(r.seccion("nel_cabezadocumento").get(0))
                .containsEntry("devengadostotal", "2200112.5")
                .containsEntry("deduccionestotal", "81500")
                .containsEntry("comprobantetotal", "2118612.5");
        assertThat(r.seccion("listanotas")).isEmpty();
    }

    @Test
    void negativoSeGuardaEnPositivoYLaNotaLlevaElValorSinDecimales() {
        RegistroNomina r = base().agregar("listaotrasdeducciones", Map.of("otradeduccion", new BigDecimal("2000300.75")))
                .armar(2026, 11, "101", "202611101");

        assertThat(r.seccion("nel_cabezadocumento").get(0)).containsEntry("comprobantetotal", "300.75");
        assertThat(r.seccion("listanotas").get(0)).containsEntry("notas", ArmadorRegistro.NOTA_NEGATIVO + "-300");
    }

    @Test
    void sinDeduccionesNoHayCabeza() {
        RegistroNomina r = new ArmadorRegistro().agregar("nel_devengados", Map.of("dotacion", 0)).armar(2026, 11, "1", "20261111");
        assertThat(r.seccion("nel_cabezadocumento")).isEmpty();
    }

    @Test
    void elOrdenDeLasFilasNoCambiaLaHuella() {
        RegistroNomina a = base().agregar("nel_bonificacion", Map.of("pago", 1, "tipobonificacion", 1))
                .agregar("nel_bonificacion", Map.of("pago", 2, "tipobonificacion", 2)).armar(2026, 11, "101", "202611101");
        RegistroNomina b = base().agregar("nel_bonificacion", Map.of("pago", 2, "tipobonificacion", 2))
                .agregar("nel_bonificacion", Map.of("pago", 1, "tipobonificacion", 1)).armar(2026, 11, "101", "202611101");
        assertThat(a.huella()).isEqualTo(b.huella());
    }

    private static ArmadorRegistro base() {
        return new ArmadorRegistro()
                .agregar("nel_devengados", Map.of("dotacion", 0, "apoyosost", 0, "indemnizacion", 0))
                .agregar("nel_basico", Map.of("diastrabajados", 30, "sueldotrabajado", new BigDecimal("2000000.00")))
                .agregar("nel_deducciones", Map.of("afc", 0));
    }
}
