package com.essenza.nomina_electronica.calculo.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.essenza.nomina_electronica.registro.RegistroNomina;
import com.essenza.nomina_electronica.registro.Valores;

/**
 * Junta las secciones calculadas de un empleado y arma el registro, con los totales del
 * documento calculados igual que el procedimiento NOMINA_ELECTRONICA_GENERACION:
 * <ul>
 * <li>devengadostotal y deduccionestotal suman todas las secciones hijas;</li>
 * <li>comprobantetotal = devengados − deducciones; si es negativo se guarda el valor absoluto y
 * se agrega una nota en listanotas con el valor negativo sin decimales;</li>
 * <li>sin la fila de nel_deducciones no hay nel_cabezadocumento (la revisión lo reporta).</li>
 * </ul>
 * Los datos que dependen del momento o del tipo de envío (fechagen, horagen, tipodocumento,
 * tiponotadocumento, nel_nominaamodificar) no son parte del cálculo: se ponen al publicar.
 */
public final class ArmadorRegistro {

    public static final String NOTA_NEGATIVO =
            "La connotación del elemento ComprobanteTotal es de carácter negativo, Comprobante Total:";

    /** Sección y columnas que suman al total de devengados. */
    static final Map<String, List<String>> DEVENGADOS = mapa(
            "nel_devengados", List.of("dotacion", "apoyosost", "teletrabajo", "bonifretiro", "indemnizacion", "reintegro"),
            "nel_basico", List.of("sueldotrabajado"),
            "nel_transporte", List.of("auxiliotransporte", "viaticomanutalojs", "viaticomanutalojns"),
            "nel_her", List.of("pago"),
            "nel_vacaciones", List.of("pago"),
            "nel_primas", List.of("pago"),
            "nel_cesantias", List.of("pago", "pagointereses"),
            "nel_incapacidad", List.of("pago"),
            "nel_licencia", List.of("pago"),
            "nel_bonificacion", List.of("pago"),
            "nel_auxilio", List.of("pago"),
            "nel_otroconcepto", List.of("pago"),
            "nel_compensacion", List.of("pago"),
            "listacomisiones", List.of("comision"));

    /** Sección y columnas que suman al total de deducciones. */
    static final Map<String, List<String>> DEDUCCIONES = mapa(
            "nel_deducciones", List.of("afc", "cooperativa", "educacion", "deuda", "embargofiscal", "pensionvoluntaria",
                    "retencionfuente", "plancomplementarios"),
            "nel_salud", List.of("deduccion"),
            "nel_fondopension", List.of("deduccion"),
            "listapagosterceros", List.of("pagosterceros"),
            "nel_fondosp", List.of("deduccionsp", "deduccionsub"),
            "nel_libranza", List.of("deduccion"),
            "listaotrasdeducciones", List.of("otradeduccion"));

    private final Map<String, List<Map<String, String>>> secciones = new TreeMap<>();

    public ArmadorRegistro agregar(String seccion, Map<String, ?> fila) {
        secciones.computeIfAbsent(seccion, s -> new ArrayList<>()).add(Valores.fila(fila));
        return this;
    }

    public ArmadorRegistro agregarTodas(String seccion, List<? extends Map<String, ?>> filas) {
        filas.forEach(f -> agregar(seccion, f));
        return this;
    }

    public boolean tiene(String seccion) {
        return !secciones.getOrDefault(seccion, List.of()).isEmpty();
    }

    public RegistroNomina armar(int anio, int mes, String empleado, String codigoNomina) {
        if (tiene("nel_devengados") && tiene("nel_deducciones")) {
            BigDecimal devengados = sumar(DEVENGADOS);
            BigDecimal deducciones = sumar(DEDUCCIONES);
            BigDecimal comprobante = devengados.subtract(deducciones);
            Map<String, Object> cabeza = new LinkedHashMap<>();
            cabeza.put("cod_numero_nomina", codigoNomina);
            cabeza.put("almacenamiento", 0);
            cabeza.put("redondeo", 0);
            cabeza.put("devengadostotal", devengados);
            cabeza.put("deduccionestotal", deducciones);
            cabeza.put("comprobantetotal", comprobante.abs());
            agregar("nel_cabezadocumento", cabeza);
            if (comprobante.signum() < 0) {
                agregar("listanotas", Map.of("cod_numero_nomina", codigoNomina,
                        "notas", NOTA_NEGATIVO + comprobante.setScale(0, RoundingMode.DOWN).toPlainString()));
            }
        }
        return new RegistroNomina(anio, mes, empleado, secciones);
    }

    private BigDecimal sumar(Map<String, List<String>> columnasPorSeccion) {
        BigDecimal total = BigDecimal.ZERO;
        for (var entrada : columnasPorSeccion.entrySet()) {
            for (Map<String, String> fila : secciones.getOrDefault(entrada.getKey(), List.of())) {
                for (String columna : entrada.getValue()) {
                    total = total.add(Valores.numero(fila.get(columna)));
                }
            }
        }
        return total;
    }

    private static Map<String, List<String>> mapa(Object... pares) {
        Map<String, List<String>> m = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            @SuppressWarnings("unchecked")
            List<String> columnas = (List<String>) pares[i + 1];
            m.put((String) pares[i], columnas);
        }
        return m;
    }
}
