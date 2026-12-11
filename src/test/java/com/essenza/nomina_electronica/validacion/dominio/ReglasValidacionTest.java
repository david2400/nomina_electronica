package com.essenza.nomina_electronica.validacion.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.essenza.nomina_electronica.registro.RegistroNomina;

class ReglasValidacionTest {

    @Test
    void registroCompletoPasaTodasLasReglas() {
        RegistroNomina r = registro("202611101", "2000000", "160000", "1840000", false);

        assertThat(new SeccionesObligatorias().revisar(r)).isEmpty();
        assertThat(new CodigoNominaDelPeriodo().revisar(r)).isEmpty();
        assertThat(new TotalesCuadran().revisar(r)).isEmpty();
        assertThat(new FechaDePago().revisar(r)).isEmpty();
    }

    @Test
    void sinFechaDePagoNoSePuedeEnviar() {
        Map<String, List<Map<String, String>>> secciones = new HashMap<>(registro("202611101", "1", "0", "1", false).secciones());
        secciones.remove("listafechapago");

        assertThat(new FechaDePago().revisar(new RegistroNomina(2026, 11, "101", secciones))).hasSize(1);
    }

    @Test
    void detectaSeccionFaltante() {
        Map<String, List<Map<String, String>>> secciones = new HashMap<>(registro("202611101", "1", "0", "1", false).secciones());
        secciones.remove("nel_trabajador");

        assertThat(new SeccionesObligatorias().revisar(new RegistroNomina(2026, 11, "101", secciones)))
                .containsExactly("Falta la sección nel_trabajador.");
    }

    @Test
    void detectaCodigoConMesDeUnDigito() {
        // Error conocido: 2026 + "1" + empleado en vez de 2026 + "01" + empleado
        RegistroNomina r = new RegistroNomina(2026, 1, "101", registro("20261101", "1", "0", "1", false).secciones());

        assertThat(new CodigoNominaDelPeriodo().revisar(r)).hasSize(1);
    }

    @Test
    void detectaTotalesQueNoCuadran() {
        assertThat(new TotalesCuadran().revisar(registro("202611101", "2000000", "160000", "1900000", false))).hasSize(1);
    }

    @Test
    void comprobanteNegativoNecesitaLaNota() {
        assertThat(new TotalesCuadran().revisar(registro("202611101", "100", "300", "200", false)))
                .containsExactly("El comprobante es negativo y falta la nota que lo explica (listanotas).");
        assertThat(new TotalesCuadran().revisar(registro("202611101", "100", "300", "200", true))).isEmpty();
    }

    /** Registro mínimo con todas las secciones obligatorias. */
    public static RegistroNomina registro(String codigo, String devengados, String deducciones, String comprobante,
            boolean conNota) {
        Map<String, List<Map<String, String>>> s = new HashMap<>();
        for (String seccion : SeccionesObligatorias.SECCIONES) {
            s.put(seccion, List.of(Map.of("cod_numero_nomina", codigo)));
        }
        s.put("listafechapago", List.of(Map.of("cod_numero_nomina", codigo, "fechapago", "2026-11-30")));
        s.put("nel_cabezadocumento", List.of(Map.of("cod_numero_nomina", codigo, "devengadostotal", devengados,
                "deduccionestotal", deducciones, "comprobantetotal", comprobante)));
        if (conNota) {
            s.put("listanotas", List.of(Map.of("cod_numero_nomina", codigo, "notas", "negativo")));
        }
        return new RegistroNomina(2026, 11, "101", s);
    }
}
