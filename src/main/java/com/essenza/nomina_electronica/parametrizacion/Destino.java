package com.essenza.nomina_electronica.parametrizacion;

import java.util.List;

/**
 * Sección de la nómina electrónica a la que va un concepto de NOMINA2. Es un catálogo cerrado: son las
 * secciones que el cálculo sabe armar. El "cómo" se calcula cada sección vive en el código; aquí solo se
 * decide qué concepto va a cuál, con qué subtipo y porcentaje.
 * <p>
 * Lo que no está en ninguna sección cae solo en "otros conceptos" (si es devengado) o en "otras
 * deducciones" (si es deducción). EXCLUIDO_DE_OTROS saca un devengado de "otros conceptos" sin ponerlo
 * en otra sección (por ejemplo, conceptos que reemplaza la causación de prestaciones).
 */
public enum Destino {
    APOYO_SOSTENIMIENTO(true, List.of(), false),
    INDEMNIZACION(true, List.of(), false),
    BONIFICACION(true, List.of(), false),
    TRANSPORTE(true, List.of(), false),
    BASICO(true, List.of(), false),
    COMISION(true, List.of(), false),
    AUXILIO(true, List.of(), false),
    /** Subtipo = tipolicencia DIAN: 1 maternidad o paternidad, 2 remunerada, 3 no remunerada. */
    LICENCIA(true, List.of("1", "2", "3"), false),
    /**
     * Además de los conceptos con TipoConcepto = 'IC' en NOMINA2, que son incapacidad de tipo 1 salvo que
     * aquí digan otro. Subtipo = tipo de incapacidad DIAN: 1 común, 2 profesional, 3 laboral.
     */
    INCAPACIDAD(true, List.of("1", "2", "3"), false),
    /**
     * Horas extra y recargos programados en el mes. Subtipo = tipoher DIAN (1 a 7); porcentaje = recargo.
     * No los saca de "otros conceptos": eso lo decide la programación del mes, como en el procedimiento.
     */
    HORA_EXTRA(true, List.of("1", "2", "3", "4", "5", "6", "7"), true),
    EXCLUIDO_DE_OTROS(true, List.of(), false),

    /** Subtipo = columna de nel_deducciones. */
    DEDUCCION(false, List.of("pensionvoluntaria", "retencionfuente", "afc", "cooperativa", "embargofiscal",
            "educacion", "deuda"), false),
    PENSION(false, List.of(), false),
    SALUD(false, List.of(), false),
    LIBRANZA(false, List.of(), false),
    PAGO_TERCEROS(false, List.of(), false),
    FONDO_SOLIDARIDAD(false, List.of(), false),
    FONDO_SUBSISTENCIA(false, List.of(), false);

    private final boolean devengado;
    private final List<String> subtipos;
    private final boolean llevaPorcentaje;

    Destino(boolean devengado, List<String> subtipos, boolean llevaPorcentaje) {
        this.devengado = devengado;
        this.subtipos = subtipos;
        this.llevaPorcentaje = llevaPorcentaje;
    }

    /** true si es una sección de devengados; false si es de deducciones. */
    public boolean devengado() {
        return devengado;
    }

    /** Subtipos válidos; vacío si la sección no lleva subtipo. */
    public List<String> subtipos() {
        return subtipos;
    }

    public boolean llevaPorcentaje() {
        return llevaPorcentaje;
    }
}
