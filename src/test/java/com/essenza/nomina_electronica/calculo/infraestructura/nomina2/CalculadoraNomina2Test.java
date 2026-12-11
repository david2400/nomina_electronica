package com.essenza.nomina_electronica.calculo.infraestructura.nomina2;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.essenza.nomina_electronica.parametrizacion.Destino;
import com.essenza.nomina_electronica.parametrizacion.ParametrizacionInicial;
import com.essenza.nomina_electronica.parametrizacion.ParametrizacionPeriodo;
import com.essenza.nomina_electronica.parametrizacion.Parametro;
import com.essenza.nomina_electronica.parametrizacion.ReglaConcepto;
import com.essenza.nomina_electronica.BasesDePrueba;
import com.essenza.nomina_electronica.calculo.ErrorCalculoException;
import com.essenza.nomina_electronica.calculo.dominio.ArmadorRegistro;
import com.essenza.nomina_electronica.registro.RegistroNomina;

/**
 * Calcula sobre una copia mínima de NOMINA2 (src/test/resources/nomina2) y compara cada sección
 * con lo que el procedimiento habría insertado. Necesita NOMINA2_TEST_URL, NOMINA2_TEST_USUARIO y
 * NOMINA2_TEST_CLAVE apuntando a una base de PRUEBA vacía (ver {@link BasesDePrueba}).
 */
@EnabledIfEnvironmentVariable(named = "NOMINA2_TEST_URL", matches = ".+")
class CalculadoraNomina2Test {

    static JdbcClient jdbc;
    static CalculadoraNomina2 calculadora;

    @BeforeAll
    static void prepararBase() {
        jdbc = BasesDePrueba.conectar("NOMINA2_TEST");
        BasesDePrueba.prepararNomina2(jdbc);
        calculadora = new CalculadoraNomina2(jdbc, new ParametrizacionInicial());
    }

    @Test
    void elUniversoSonLosEmpleadosConNominaActivaYContratoVigente() {
        assertThat(calculadora.empleadosDelPeriodo(2026, 11)).containsExactly("101", "102");
    }

    @Test
    void empleadoConDeTodoDaLasMismasSeccionesQueElProcedimiento() {
        RegistroNomina r = calculadora.calcular(2026, 11, "101");

        assertThat(r.seccion("nel_informaciongeneral")).containsExactly(
                fila("cod_numero_nomina", "202611101", "periodonomina", "4", "tipomoneda", "COP"));
        assertThat(r.seccion("nel_numerosecuenciaxml")).containsExactly(fila("cod_numero_nomina", "202611101", "prefijo", "CQN"));
        assertThat(r.seccion("nel_periodo")).containsExactly(fila("cod_numero_nomina", "202611101",
                "fechaingreso", "2024-03-01", "fecharetiro", null, "fechaliquidacioninicio", "2026-11-01",
                "fechaliquidacionfin", "2026-11-30", "tiempolaborado", "30"));
        assertThat(r.seccion("listafechapago")).containsExactly(fila("cod_numero_nomina", "202611101", "fechapago", "2026-11-30"));
        assertThat(r.seccion("nel_pago")).containsExactly(fila("cod_numero_nomina", "202611101", "forma", "1", "metodo", "31",
                "tipocuenta", "Ahorros", "banco", "Davivienda", "numerocuenta", "0012345678"));
        assertThat(r.seccion("nel_trabajador").get(0))
                .containsEntry("tipotrabajador", "01").containsEntry("subtipotrabajador", "01")
                .containsEntry("tipodocumento", "13").containsEntry("segundoapellido", ".")
                .containsEntry("lugartrabajomunicipiociudad", "63001")
                .containsEntry("lugartrabajodireccion", "Centro Cll 16 15-22")
                .containsEntry("salariointegral", "0").containsEntry("sueldo", "2000000")
                .containsEntry("codigotrabajador", "101");

        assertThat(r.seccion("nel_devengados")).containsExactly(fila("cod_numero_nomina", "202611101", "dotacion", "0",
                "apoyosost", "0", "teletrabajo", "0", "bonifretiro", "0", "indemnizacion", "0", "reintegro", "0"));
        assertThat(r.seccion("nel_basico")).containsExactly(fila("diastrabajados", "30", "sueldotrabajado", "2000000"));
        assertThat(r.seccion("nel_transporte")).containsExactly(
                fila("auxiliotransporte", "200000", "viaticomanutalojs", null, "viaticomanutalojns", null));
        assertThat(r.seccion("nel_her")).containsExactly(fila("horainicio", null, "horafin", null, "cantidad", "10",
                "porcentaje", "25", "tipoher", "1", "pago", "104167"));
        assertThat(r.seccion("listacomisiones")).containsExactly(fila("comision", "50000"));
        assertThat(r.seccion("nel_bonificacion")).containsExactly(
                fila("pago", "20000", "tipobonificacion", "2"), fila("pago", "30000", "tipobonificacion", "1"));
        assertThat(r.seccion("nel_incapacidad")).containsExactly(fila("fechainicio", "2026-11-03", "fechafin", "2026-11-05",
                "cantidad", "3", "pago", "200000", "tipo", "1"));
        assertThat(r.seccion("nel_auxilio")).containsExactly(fila("pago", "15000", "tipoauxilio", "2"));
        assertThat(r.seccion("nel_licencia")).containsExactly(fila("fechainicio", null, "fechafin", null, "cantidad", "2",
                "pago", "133333", "tipolicencia", "1"));
        assertThat(r.seccion("nel_otroconcepto")).containsExactlyInAnyOrder(
                fila("descripcionconcepto", "Prima técnica", "pago", "10000", "tipoconcepto", "1"),
                fila("descripcionconcepto", "Causación Vacaciones", "pago", "90000", "tipoconcepto", "2"));
        assertThat(r.seccion("nel_cesantias")).containsExactly(fila("pago", "180000", "porcentaje", "1", "pagointereses", "1800"));
        assertThat(r.seccion("nel_primas")).containsExactly(fila("cantidad", "30", "pago", "170000"));

        assertThat(r.seccion("nel_deducciones")).containsExactly(fila("cod_numero_nomina", "202611101",
                "pensionvoluntaria", "0", "retencionfuente", "25000", "afc", "0", "cooperativa", "0", "embargofiscal", "0",
                "plancomplementarios", null, "educacion", "0", "reintegro", null, "deuda", "0"));
        assertThat(r.seccion("nel_salud")).containsExactly(fila("porcentaje", "4", "deduccion", "80000"));
        assertThat(r.seccion("nel_fondopension")).containsExactly(fila("porcentaje", "4", "deduccion", "80000"));
        assertThat(r.seccion("nel_fondosp")).containsExactly(fila("porcentaje", "0.5", "deduccionsp", "10000",
                "porcentajesub", "0.5", "deduccionsub", "10000"));
        assertThat(r.seccion("nel_libranza")).containsExactly(fila("descripcion", "LIBRANZAS", "deduccion", "50000"));
        assertThat(r.seccion("listaotrasdeducciones")).containsExactly(fila("otradeduccion", "5000"));
        assertThat(r.seccion("listapagosterceros")).isEmpty();
        assertThat(r.seccion("nel_vacaciones")).isEmpty();

        assertThat(r.seccion("nel_cabezadocumento")).containsExactly(fila("cod_numero_nomina", "202611101",
                "almacenamiento", "0", "redondeo", "0", "devengadostotal", "3204300", "deduccionestotal", "260000",
                "comprobantetotal", "2944300"));
        assertThat(r.seccion("listanotas")).isEmpty();
    }

    @Test
    void comprobanteNegativoQuedaEnPositivoConSuNota() {
        RegistroNomina r = calculadora.calcular(2026, 11, "102");

        assertThat(r.seccion("nel_informaciongeneral").get(0)).containsEntry("periodonomina", "5");
        assertThat(r.seccion("nel_periodo").get(0)).containsEntry("fechaingreso", "2026-11-10")
                .containsEntry("fechaliquidacioninicio", "2026-11-10").containsEntry("tiempolaborado", "21");
        assertThat(r.seccion("listafechapago")).containsExactly(fila("cod_numero_nomina", "202611102", "fechapago", "2026-11-29"));
        assertThat(r.seccion("nel_pago").get(0)).containsEntry("metodo", "98").containsEntry("tipocuenta", null)
                .containsEntry("banco", null);
        assertThat(r.seccion("nel_trabajador").get(0)).containsEntry("tipodocumento", "22")
                .containsEntry("segundoapellido", "Lopez").containsEntry("otrosnombres", null);
        assertThat(r.seccion("nel_otroconcepto")).isEmpty();
        assertThat(r.seccion("nel_salud")).containsExactly(fila("porcentaje", "0", "deduccion", "0"));
        assertThat(r.seccion("nel_fondopension")).containsExactly(fila("porcentaje", "0", "deduccion", "0"));
        assertThat(r.seccion("nel_cabezadocumento").get(0)).containsEntry("devengadostotal", "1000000")
                .containsEntry("deduccionestotal", "1200000").containsEntry("comprobantetotal", "200000");
        assertThat(r.seccion("listanotas")).containsExactly(fila("cod_numero_nomina", "202611102",
                "notas", ArmadorRegistro.NOTA_NEGATIVO + "-200000"));
    }

    @Test
    void calcularDosVecesDaLaMismaHuella() {
        assertThat(calculadora.calcular(2026, 11, "101").huella()).isEqualTo(calculadora.calcular(2026, 11, "101").huella());
    }

    @Test
    void erroresDeDatosQuedanComoErrorDelEmpleado() {
        assertThatThrownBy(() -> calculadora.calcular(2026, 11, "103")).isInstanceOf(ErrorCalculoException.class)
                .hasMessageContaining("no tiene nómina activa");
        assertThatThrownBy(() -> calculadora.calcular(2026, 11, "A-1")).isInstanceOf(ErrorCalculoException.class);
        assertThatThrownBy(() -> calculadora.calcular(2022, 12, "101")).isInstanceOf(ErrorCalculoException.class)
                .hasMessageContaining("2023");
    }

    private static Map<String, String> fila(String... pares) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            m.put(pares[i], pares[i + 1]);
        }
        return m;
    }


    @Test
    void lasListasYLosValoresFijosSalenDeLaParametrizacionDelPeriodo() {
        ParametrizacionInicial inicial = new ParametrizacionInicial();
        List<ReglaConcepto> reglas = new java.util.ArrayList<>(inicial.reglas().stream()
                .filter(r -> r.concepto() != 7 && r.concepto() != 2).toList());
        // Hora extra diurna con otro recargo, y comisiones sin regla: caen en "otros conceptos".
        reglas.add(new ReglaConcepto(2, Destino.HORA_EXTRA, "1", new java.math.BigDecimal("30")));
        java.util.Map<Parametro, String> parametros = new java.util.EnumMap<>(
                inicial.vigente(2026, 11).parametros());
        parametros.put(Parametro.PORCENTAJE_SALUD, "4.5");
        parametros.put(Parametro.BANCO, "Bancolombia");
        CalculadoraNomina2 otra = new CalculadoraNomina2(jdbc,
                (anio, mes) -> new ParametrizacionPeriodo(anio, mes, reglas, parametros));

        RegistroNomina r = otra.calcular(2026, 11, "101");

        assertThat(r.seccion("nel_her").get(0)).containsEntry("porcentaje", "30").containsEntry("tipoher", "1");
        assertThat(r.seccion("listacomisiones")).isEmpty();
        assertThat(r.seccion("nel_otroconcepto")).contains(fila("descripcionconcepto", "Comisiones", "pago", "50000",
                "tipoconcepto", "1"));
        assertThat(r.seccion("nel_salud").get(0)).containsEntry("porcentaje", "4.5");
        assertThat(r.seccion("nel_pago").get(0)).containsEntry("banco", "Bancolombia");
    }
}
