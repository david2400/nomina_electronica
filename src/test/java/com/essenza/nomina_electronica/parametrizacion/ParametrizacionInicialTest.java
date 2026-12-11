package com.essenza.nomina_electronica.parametrizacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** La carga inicial reproduce las listas del procedimiento: cada concepto una sola vez y todo válido. */
class ParametrizacionInicialTest {

    private final ParametrizacionInicial inicial = new ParametrizacionInicial();

    @Test
    void cadaConceptoTieneUnaSolaReglaValida() {
        Set<Integer> vistos = new HashSet<>();
        for (ReglaConcepto r : inicial.reglas()) {
            assertThat(vistos.add(r.concepto())).as("concepto %s repetido", r.concepto()).isTrue();
            if (r.destino().subtipos().isEmpty()) {
                assertThat(r.subtipo()).as("subtipo de %s", r.concepto()).isNull();
            } else {
                assertThat(r.destino().subtipos()).as("subtipo de %s", r.concepto()).contains(r.subtipo());
            }
            assertThat(r.porcentaje() != null).as("porcentaje de %s", r.concepto()).isEqualTo(r.destino().llevaPorcentaje());
        }
        assertThat(vistos).hasSize(66);
    }

    @Test
    void tieneLasListasDelProcedimiento() {
        ParametrizacionPeriodo p = inicial.vigente(2026, 11);
        assertThat(p.conceptos(Destino.BONIFICACION)).containsExactly(39, 94, 95, 96, 100, 101, 108, 211, 253);
        assertThat(p.conceptos(Destino.EXCLUIDO_DE_OTROS)).containsExactly(15, 31, 32, 37, 127);
        assertThat(p.conceptos(Destino.DEDUCCION, "deuda")).containsExactly(40, 53, 130, 261);
        assertThat(p.conceptos(Destino.LICENCIA, "3")).containsExactly(157);
        assertThat(p.regla(5)).hasValueSatisfying(r -> assertThat(r.porcentaje()).isEqualByComparingTo("80"));
        assertThat(p.parametro(Parametro.PREFIJO)).isEqualTo("CQN");
    }
}
