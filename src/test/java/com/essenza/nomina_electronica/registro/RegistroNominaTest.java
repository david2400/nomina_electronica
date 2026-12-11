package com.essenza.nomina_electronica.registro;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class RegistroNominaTest {

    @Test
    void laHuellaNoDependeDelOrdenDeSeccionesNiColumnas() {
        Map<String, List<Map<String, String>>> a = new LinkedHashMap<>();
        a.put("nel_basico", List.of(fila("diastrabajados", "30", "sueldotrabajado", "2000000")));
        a.put("nel_trabajador", List.of(fila("numerodocumento", "123", "salario", "2000000")));
        Map<String, List<Map<String, String>>> b = new LinkedHashMap<>();
        b.put("nel_trabajador", List.of(fila("salario", "2000000", "numerodocumento", "123")));
        b.put("nel_basico", List.of(fila("sueldotrabajado", "2000000", "diastrabajados", "30")));

        assertThat(new RegistroNomina(2026, 11, "101", a).huella())
                .isEqualTo(new RegistroNomina(2026, 11, "101", b).huella());
    }

    @Test
    void cualquierCambioDeValorCambiaLaHuellaYApareceEnLasDiferencias() {
        RegistroNomina antes = new RegistroNomina(2026, 11, "101",
                Map.of("nel_basico", List.of(fila("diastrabajados", "30", "sueldotrabajado", "2000000"))));
        RegistroNomina despues = new RegistroNomina(2026, 11, "101",
                Map.of("nel_basico", List.of(fila("diastrabajados", "30", "sueldotrabajado", "2150000")),
                        "nel_her", List.of(fila("cantidad", "4"))));

        assertThat(despues.huella()).isNotEqualTo(antes.huella());
        assertThat(despues.diferenciasCon(antes))
                .containsEntry("nel_basico", "sueldotrabajado: 2000000 -> 2150000")
                .containsEntry("nel_her", "antes 0 filas, ahora 1");
    }

    @Test
    void unNuloEsDistintoDeUnTextoVacio() {
        Map<String, String> conNulo = new LinkedHashMap<>();
        conNulo.put("fecharetiro", null);
        RegistroNomina a = new RegistroNomina(2026, 11, "101", Map.of("nel_periodo", List.of(conNulo)));
        RegistroNomina b = new RegistroNomina(2026, 11, "101", Map.of("nel_periodo", List.of(fila("fecharetiro", ""))));

        assertThat(a.huella()).isNotEqualTo(b.huella());
    }

    static Map<String, String> fila(String... pares) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            m.put(pares[i], pares[i + 1]);
        }
        return m;
    }
}
