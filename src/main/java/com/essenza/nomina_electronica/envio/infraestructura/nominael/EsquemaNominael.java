package com.essenza.nomina_electronica.envio.infraestructura.nominael;

import java.util.List;

/**
 * Tablas de NOMINAEL que forman un registro y las columnas que el servicio calcula, tomadas de los
 * INSERT del procedimiento NOMINA_ELECTRONICA_GENERACION. Quedan fuera las que se ponen al enviar
 * (fechagen, horagen, tipodocumento, tiponotadocumento) y las llaves (cod_devengado, cod_deduccion).
 */
final class EsquemaNominael {

    enum Padre {
        /** Se une por cod_numero_nomina. */
        NINGUNO,
        /** Hija de nel_devengados: se une por cod_devengado. */
        DEVENGADO,
        /** Hija de nel_deducciones: se une por cod_deduccion. */
        DEDUCCION
    }

    record Seccion(String tabla, Padre padre, List<String> columnas) {
    }

    static final List<Seccion> SECCIONES = List.of(
            principal("nel_informaciongeneral", "periodonomina", "tipomoneda"),
            principal("nel_numerosecuenciaxml", "prefijo"),
            principal("nel_periodo", "fechaingreso", "fecharetiro", "fechaliquidacioninicio", "fechaliquidacionfin",
                    "tiempolaborado"),
            principal("listafechapago", "fechapago"),
            principal("nel_pago", "forma", "metodo", "tipocuenta", "banco", "numerocuenta"),
            principal("nel_lugargeneracionxml", "pais", "departamentoestado", "municipiociudad", "idioma"),
            principal("nel_trabajador", "tipotrabajador", "subtipotrabajador", "altoriesgopension", "tipodocumento",
                    "numerodocumento", "primerapellido", "segundoapellido", "primernombre", "otrosnombres",
                    "lugartrabajopais", "lugartrabajodepartamentoestado", "lugartrabajomunicipiociudad",
                    "lugartrabajodireccion", "salariointegral", "tipocontrato", "sueldo", "codigotrabajador"),
            principal("nel_devengados", "dotacion", "apoyosost", "teletrabajo", "bonifretiro", "indemnizacion", "reintegro"),
            devengado("nel_incapacidad", "fechainicio", "fechafin", "cantidad", "pago", "tipo"),
            devengado("nel_vacaciones", "fechainicio", "fechafin", "cantidad", "tipovacacion", "pago"),
            devengado("nel_bonificacion", "pago", "tipobonificacion"),
            devengado("nel_transporte", "auxiliotransporte", "viaticomanutalojs", "viaticomanutalojns"),
            devengado("nel_basico", "diastrabajados", "sueldotrabajado"),
            devengado("listacomisiones", "comision"),
            devengado("nel_her", "horainicio", "horafin", "cantidad", "porcentaje", "tipoher", "pago"),
            devengado("nel_otroconcepto", "descripcionconcepto", "pago", "tipoconcepto"),
            devengado("nel_cesantias", "pago", "porcentaje", "pagointereses"),
            devengado("nel_auxilio", "pago", "tipoauxilio"),
            devengado("nel_licencia", "fechainicio", "fechafin", "cantidad", "pago", "tipolicencia"),
            devengado("nel_primas", "cantidad", "pago"),
            principal("nel_deducciones", "pensionvoluntaria", "retencionfuente", "afc", "cooperativa", "embargofiscal",
                    "plancomplementarios", "educacion", "reintegro", "deuda"),
            deduccion("nel_fondopension", "porcentaje", "deduccion"),
            deduccion("nel_libranza", "descripcion", "deduccion"),
            deduccion("nel_salud", "porcentaje", "deduccion"),
            deduccion("listapagosterceros", "pagosterceros"),
            deduccion("nel_fondosp", "porcentaje", "deduccionsp", "porcentajesub", "deduccionsub"),
            deduccion("listaotrasdeducciones", "otradeduccion"),
            principal("nel_cabezadocumento", "almacenamiento", "redondeo", "devengadostotal", "deduccionestotal",
                    "comprobantetotal"),
            principal("listanotas", "notas"));

    private EsquemaNominael() {
    }

    private static Seccion principal(String tabla, String... columnas) {
        return new Seccion(tabla, Padre.NINGUNO, List.of(columnas));
    }

    private static Seccion devengado(String tabla, String... columnas) {
        return new Seccion(tabla, Padre.DEVENGADO, List.of(columnas));
    }

    private static Seccion deduccion(String tabla, String... columnas) {
        return new Seccion(tabla, Padre.DEDUCCION, List.of(columnas));
    }
}
