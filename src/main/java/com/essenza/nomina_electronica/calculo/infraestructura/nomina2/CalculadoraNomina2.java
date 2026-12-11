package com.essenza.nomina_electronica.calculo.infraestructura.nomina2;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.essenza.nomina_electronica.calculo.CalculadoraNomina;
import com.essenza.nomina_electronica.calculo.ErrorCalculoException;
import com.essenza.nomina_electronica.calculo.dominio.ArmadorRegistro;
import com.essenza.nomina_electronica.registro.RegistroNomina;

/**
 * Copia, para un solo empleado, del procedimiento NOMINA_ELECTRONICA_GENERACION (versión del
 * 03/12/2026) sin escribir nada: cada consulta repite la del procedimiento, filtrada por el
 * empleado, y su resultado es una sección del registro con los nombres de columna de NOMINAEL.
 * Usa las funciones que ya existen en NOMINA2 (FC_ULT_CONTRATO_POR_ID y FC_CAUSACION_FUNCIONARIO)
 * para dar exactamente lo mismo que el procedimiento.
 * <p>
 * Solo calcula periodos desde enero de 2023: antes de eso el procedimiento usaba otras reglas
 * para vacaciones, cesantías y primas, y esos meses ya están enviados.
 */
@Component
class CalculadoraNomina2 implements CalculadoraNomina {

    static final int PRIMER_ANIO = 2023;

    /** Filtro común: la nómina activa del empleado en el periodo. */
    private static final String NOMINA_DEL_EMPLEADO = """
            nm.Anio = :anio AND nm.Mes = :mes AND nm.Estado = 'A' AND nm.IdEmpleado = :emp""";

    /** Filtro de #tmp_nomina: solo filas con deducción que afectan al empleado. */
    private static final String DEDUCCIONES_DEL_EMPLEADO = NOMINA_DEL_EMPLEADO + " " + """
             AND nm.ValorDeducido > 0 AND nm.Afecta = 'E'""";

    /** #tmp_conceptos_suplementario: conceptos de horas extra y recargos programados en el mes. */
    private static final String CONCEPTOS_SUPLEMENTARIOS = """
            SELECT DISTINCT p.AbreviadoConcepto, c.Nombre, p.PorcenAplica
            FROM dbo.Programacion_Consolidado_Mes p
            INNER JOIN dbo.Concepto c ON p.AbreviadoConcepto = c.Id
            WHERE p.Anio = :anio AND p.Mes = :mes AND p.PorcenAplica <> 0 AND p.AbreviadoConcepto <> 1""";

    private final JdbcClient nomina2;

    CalculadoraNomina2(@Qualifier(Nomina2DataSourceConfig.NOMINA2) JdbcClient nomina2) {
        this.nomina2 = nomina2;
    }

    @Override
    public List<String> empleadosDelPeriodo(int anio, int mes) {
        return nomina2.sql("""
                SELECT DISTINCT n.IdEmpleado
                FROM dbo.Nomina n
                INNER JOIN dbo.Contratos c ON n.IdContrato = c.Id AND c.Consec = dbo.FC_ULT_CONTRATO_POR_ID(n.IdContrato)
                INNER JOIN dbo.Empleados e ON n.IdEmpleado = e.Id
                WHERE n.Anio = :anio AND n.Mes = :mes AND n.Estado = 'A'
                ORDER BY n.IdEmpleado
                """)
                .param("anio", anio).param("mes", mes)
                .query((rs, i) -> rs.getString(1).trim())
                .list();
    }

    @Override
    public RegistroNomina calcular(int anio, int mes, String empleado) {
        if (anio < PRIMER_ANIO) {
            throw new ErrorCalculoException("El servicio solo calcula periodos desde enero de " + PRIMER_ANIO + ".");
        }
        if (!empleado.matches("\\d{1,9}")) {
            throw new ErrorCalculoException("El código de empleado " + empleado + " no es un número.");
        }
        int idEmpleado = Integer.parseInt(empleado);
        Map<String, Object> p = Map.of("anio", anio, "mes", mes, "emp", idEmpleado);
        Contrato contrato = contrato(p)
                .orElseThrow(() -> new ErrorCalculoException(
                        "El empleado " + empleado + " no tiene nómina activa con contrato vigente en el periodo."));
        Map<String, Object> pc = new HashMap<>(p);
        pc.put("idContrato", contrato.id());
        pc.put("consec", contrato.consec());

        String codigo = String.format("%04d%02d%d", anio, mes, idEmpleado);
        ArmadorRegistro r = new ArmadorRegistro();

        r.agregar("nel_informaciongeneral", fila("cod_numero_nomina", codigo,
                "periodonomina", contrato.frecuenciaPago() != null && contrato.frecuenciaPago() == 1 ? 4 : 5,
                "tipomoneda", "COP"));
        r.agregar("nel_numerosecuenciaxml", fila("cod_numero_nomina", codigo, "prefijo", "CQN"));
        r.agregar("nel_lugargeneracionxml", fila("cod_numero_nomina", codigo, "pais", "CO",
                "departamentoestado", "63", "municipiociudad", "63001", "idioma", "es"));
        conCodigo(r, codigo, "nel_periodo", filas(PERIODO, pc));
        conCodigo(r, codigo, "listafechapago", filas(FECHAS_PAGO, p));
        conCodigo(r, codigo, "nel_pago", filas(PAGO, p));
        conCodigo(r, codigo, "nel_trabajador", filas(TRABAJADOR, pc));

        // Devengados
        conCodigo(r, codigo, "nel_devengados", filas(DEVENGADOS, p));
        r.agregarTodas("nel_incapacidad", filas(INCAPACIDADES, p));
        r.agregarTodas("nel_bonificacion", filas(BONIFICACIONES, p));
        r.agregarTodas("nel_transporte", filas(TRANSPORTE, p));
        List<Map<String, Object>> basico = filas(BASICO, pc);
        r.agregarTodas("nel_basico", basico.isEmpty() ? List.of(fila("diastrabajados", 0, "sueldotrabajado", 0)) : basico);
        r.agregarTodas("listacomisiones", filas(COMISIONES, p));
        r.agregarTodas("nel_her", filas(HORAS_EXTRA, p));
        r.agregarTodas("nel_otroconcepto", filas(OTROS_CONCEPTOS, p));
        BigDecimal causacionVacaciones = causacion(p, "VAC");
        if (causacionVacaciones != null && causacionVacaciones.signum() > 0) {
            r.agregar("nel_otroconcepto", fila("descripcionconcepto", "Causación Vacaciones",
                    "pago", causacionVacaciones, "tipoconcepto", 2));
        }
        r.agregar("nel_cesantias", fila("pago", causacion(p, "CES"), "porcentaje", 1,
                "pagointereses", causacion(p, "CES_I")));
        r.agregarTodas("nel_auxilio", filas(AUXILIOS, p));
        r.agregarTodas("nel_licencia", filas(LICENCIAS, p));
        r.agregar("nel_primas", fila("cantidad", causacion(p, "PRI_C"), "pago", causacion(p, "PRI")));

        // Deducciones: como en el procedimiento, las hijas solo existen si hay fila en nel_deducciones.
        conCodigo(r, codigo, "nel_deducciones", filas(DEDUCCIONES, p));
        if (r.tiene("nel_deducciones")) {
            List<Map<String, Object>> pension = filas(FONDO_PENSION, p);
            r.agregarTodas("nel_fondopension", pension.isEmpty() ? List.of(fila("porcentaje", 0, "deduccion", 0)) : pension);
            r.agregarTodas("nel_libranza", filas(LIBRANZAS, p));
            List<Map<String, Object>> salud = filas(SALUD, p);
            r.agregarTodas("nel_salud", salud.isEmpty() ? List.of(fila("porcentaje", 0, "deduccion", 0)) : salud);
            r.agregarTodas("listapagosterceros", filas(PAGOS_TERCEROS, p));
            r.agregarTodas("nel_fondosp", filas(FONDO_SOLIDARIDAD, p));
            r.agregarTodas("listaotrasdeducciones", filas(OTRAS_DEDUCCIONES, p));
        }
        return r.armar(anio, mes, empleado, codigo);
    }

    record Contrato(int id, int consec, Integer frecuenciaPago) {
    }

    /**
     * #tmp_nel_informacion: el contrato del empleado en el periodo (el de mayor consecutivo). La excepción
     * fija del procedimiento para el empleado 20307 en julio de 2022 no aplica: ese periodo no se calcula aquí.
     */
    private Optional<Contrato> contrato(Map<String, Object> p) {
        return nomina2.sql("""
                SELECT TOP (1) n.IdContrato, c.Consec, e.IdFrecuenciaPago
                FROM dbo.Nomina n
                INNER JOIN dbo.Contratos c ON n.IdContrato = c.Id AND c.Consec = dbo.FC_ULT_CONTRATO_POR_ID(n.IdContrato)
                INNER JOIN dbo.Empleados e ON n.IdEmpleado = e.Id
                WHERE n.Anio = :anio AND n.Mes = :mes AND n.Estado = 'A' AND n.IdEmpleado = :emp
                ORDER BY c.Consec DESC, n.IdContrato DESC
                """)
                .params(p)
                .query((rs, i) -> new Contrato(rs.getInt(1), rs.getInt(2), (Integer) rs.getObject(3, Integer.class)))
                .optional();
    }

    /**
     * dbo.FC_CAUSACION_FUNCIONARIO(anio, mes, empleado, tipo) de NOMINA2. El año y el mes van como texto
     * ('2026', '05'), igual que los recibía el procedimiento desde PHP; si la función los declara como
     * número, SQL Server los convierte igual.
     */
    private BigDecimal causacion(Map<String, Object> p, String tipo) {
        return nomina2.sql("SELECT dbo.FC_CAUSACION_FUNCIONARIO(:anioTexto, :mesTexto, :emp, :tipo)")
                .param("anioTexto", String.valueOf(p.get("anio")))
                .param("mesTexto", String.format("%02d", (Integer) p.get("mes")))
                .param("emp", p.get("emp")).param("tipo", tipo)
                .query((rs, i) -> rs.getBigDecimal(1))
                .optional().orElse(null);
    }

    private List<Map<String, Object>> filas(String sql, Map<String, Object> parametros) {
        return nomina2.sql(sql).params(parametros).query().listOfRows();
    }

    private static void conCodigo(ArmadorRegistro r, String codigo, String seccion, List<Map<String, Object>> filas) {
        for (Map<String, Object> f : filas) {
            Map<String, Object> conCodigo = new LinkedHashMap<>();
            conCodigo.put("cod_numero_nomina", codigo);
            conCodigo.putAll(f);
            r.agregar(seccion, conCodigo);
        }
    }

    /** Fila con valores que pueden ser null (Map.of no los admite). */
    private static Map<String, Object> fila(Object... pares) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            m.put((String) pares[i], pares[i + 1]);
        }
        return m;
    }

    // ---------------------------------------------------------------- consultas, en el orden del procedimiento

    private static final String PERIODO = """
            SELECT c.FecIni AS fechaingreso, c.FecRetiro AS fecharetiro,
                   CASE WHEN YEAR(c.FecIni) = :anio AND MONTH(c.FecIni) = :mes THEN c.FecIni
                        ELSE DATEFROMPARTS(:anio, :mes, 1) END AS fechaliquidacioninicio,
                   CASE WHEN YEAR(c.FecRetiro) = :anio AND MONTH(c.FecRetiro) = :mes THEN c.FecRetiro
                        ELSE EOMONTH(DATEFROMPARTS(:anio, :mes, 1)) END AS fechaliquidacionfin,
                   ISNULL((SELECT SUM(CASE WHEN CONVERT(INT, a.NRO_DIAS_COTI_SALUD) > 0 THEN CONVERT(INT, a.NRO_DIAS_COTI_SALUD)
                                           ELSE CONVERT(INT, a.NRO_DIAS_COTI_AFP) END)
                           FROM dbo.EstructuraAportes a
                           WHERE a.ANIO = :anio AND a.MES = :mes AND a.IdEmpleado = :emp), 0) AS tiempolaborado
            FROM dbo.Contratos c
            WHERE c.Id = :idContrato AND c.Consec = dbo.FC_ULT_CONTRATO_POR_ID(:idContrato)
            """;

    /** Última transferencia de nómina o pago de tesorería (último día del mes), y aparte la de DaviPlata. */
    private static final String FECHAS_PAGO = """
            SELECT CONVERT(DATE, MAX(x.fecha)) AS fechapago
            FROM (SELECT t.FECHA_GENERACION AS fecha FROM dbo.EstructuraTransferencia t
                  WHERE t.ANIO = :anio AND t.MES = :mes AND t.CLASE_LIQ = 'N' AND t.IDEMPLEADO = :emp
                  UNION ALL
                  SELECT EOMONTH(DATEFROMPARTS(:anio, :mes, 1)) FROM dbo.PagosTesoreria pt
                  WHERE pt.ANIO = :anio AND pt.MES = :mes AND pt.IDEMPLEADO = :emp) x
            HAVING COUNT(*) > 0
            UNION ALL
            SELECT CONVERT(DATE, MAX(d.fecha_generacion)) FROM dbo.EstructuraTransferenciaDaviPlata d
            WHERE d.ANIO = :anio AND d.MES = :mes AND d.IDEMPLEADO = :emp
            HAVING COUNT(*) > 0
            """;

    private static final String PAGO = """
            SELECT 1 AS forma, CASE e.TipoEmpleado WHEN 3 THEN 98 ELSE 31 END AS metodo,
                   CASE e.TipoEmpleado WHEN 3 THEN NULL ELSE 'Ahorros' END AS tipocuenta,
                   CASE e.TipoEmpleado WHEN 3 THEN NULL ELSE 'Davivienda' END AS banco,
                   e.CuentaAhorros AS numerocuenta
            FROM dbo.Empleados e WHERE e.Id = :emp
            """;

    private static final String TRABAJADOR = """
            SELECT RIGHT('00' + LTRIM(RTRIM(tc.IdEstructura)), 2) AS tipotrabajador,
                   CASE WHEN e.SubtipoCotizante = '04' THEN '01'
                        ELSE CASE WHEN e.SubtipoCotizante = '05' THEN '00' ELSE e.SubtipoCotizante END END AS subtipotrabajador,
                   0 AS altoriesgopension,
                   CASE WHEN e.IdTipoIdentificacion = 51 THEN 22 ELSE e.IdTipoIdentificacion END AS tipodocumento,
                   e.NroIdentificacion AS numerodocumento,
                   e.Ape1 AS primerapellido,
                   CASE WHEN e.Ape2 = '' THEN '.' ELSE ISNULL(e.Ape2, '.') END AS segundoapellido,
                   e.Nom1 AS primernombre,
                   e.Nom2 AS otrosnombres,
                   'CO' AS lugartrabajopais,
                   e.IdDptoLabora AS lugartrabajodepartamentoestado,
                   e.IdDptoLabora + '' + e.IdCiudadLabora AS lugartrabajomunicipiociudad,
                   e.Barrio + ' ' + e.DirResidencia AS lugartrabajodireccion,
                   CASE tc.SalarioIntegral WHEN 'S' THEN 1 ELSE 0 END AS salariointegral,
                   tc.TipoNomElectronica AS tipocontrato,
                   c.Salario AS sueldo,
                   e.Id AS codigotrabajador
            FROM dbo.Contratos c
            INNER JOIN dbo.Empleados e ON e.Id = :emp
            INNER JOIN dbo.TipoContratos tc ON c.IdTipoContrato = tc.Id
            WHERE c.Consec = :consec
            """;

    private static final String DEVENGADOS = """
            SELECT 0 AS dotacion,
                   ISNULL((SELECT SUM(ISNULL(nm.ValorDevengado, 0)) FROM dbo.Nomina nm
                           WHERE %1$s AND nm.IdConcepto = 120), 0) AS apoyosost,
                   0 AS teletrabajo, 0 AS bonifretiro,
                   ISNULL((SELECT SUM(ISNULL(nm.ValorDevengado, 0)) FROM dbo.Nomina nm
                           WHERE %1$s AND nm.IdConcepto IN (81, 222, 234)), 0) AS indemnizacion,
                   0 AS reintegro
            """.formatted(NOMINA_DEL_EMPLEADO);

    private static final String INCAPACIDADES = """
            SELECT CASE WHEN YEAR(nv.FecIniICReal) = nm.Anio AND MONTH(nv.FecIniICReal) = nm.Mes THEN nv.FecIniICReal END AS fechainicio,
                   CASE WHEN YEAR(nv.FecFinICReal) = nm.Anio AND MONTH(nv.FecFinICReal) = nm.Mes THEN nv.FecFinICReal END AS fechafin,
                   SUM(ISNULL(nm.Cantidad, 0)) AS cantidad,
                   SUM(nm.ValorDevengado) AS pago,
                   CASE WHEN nm.IdConcepto = 155 THEN 3 ELSE 1 END AS tipo
            FROM dbo.Nomina nm
            INNER JOIN dbo.Novedades nv ON nm.IdNovedad = nv.Id
            WHERE %s AND nm.IdNovedad IS NOT NULL
              AND nm.IdConcepto IN (SELECT c.Id FROM dbo.Concepto c WHERE c.TipoConcepto = 'IC' OR nm.IdConcepto = 155)
            GROUP BY nv.FecIniICReal, nv.FecFinICReal, nm.IdNovedad, nm.Anio, nm.Mes, nm.IdConcepto
            """.formatted(NOMINA_DEL_EMPLEADO);

    private static final String BONIFICACIONES = """
            SELECT SUM(ISNULL(nm.ValorDevengado - nm.ValorDeducido, 0)) AS pago,
                   CASE WHEN c.ConstituyeSalario = 'S' THEN 1 ELSE 2 END AS tipobonificacion
            FROM dbo.Nomina nm
            INNER JOIN dbo.Concepto c ON nm.IdConcepto = c.Id
            WHERE %s AND nm.IdConcepto IN (39, 94, 95, 96, 100, 101, 108, 211, 253)
            GROUP BY c.ConstituyeSalario
            """.formatted(NOMINA_DEL_EMPLEADO);

    private static final String TRANSPORTE = """
            SELECT SUM(ISNULL(nm.ValorDevengado, 0)) AS auxiliotransporte,
                   NULL AS viaticomanutalojs, NULL AS viaticomanutalojns
            FROM dbo.Nomina nm
            INNER JOIN dbo.Concepto c ON nm.IdConcepto = c.Id
            WHERE %s AND nm.IdConcepto IN (12)
            GROUP BY nm.IdConcepto
            """.formatted(NOMINA_DEL_EMPLEADO);

    private static final String BASICO = """
            SELECT SUM(ISNULL(nm.Cantidad, 0)) AS diastrabajados, SUM(ISNULL(nm.ValorDevengado, 0)) AS sueldotrabajado
            FROM dbo.Nomina nm
            INNER JOIN dbo.Concepto c ON nm.IdConcepto = c.Id
            INNER JOIN dbo.Contratos co ON co.Consec = :consec
            WHERE %s AND nm.IdConcepto IN (1)
            GROUP BY co.IdTipoContrato
            """.formatted(NOMINA_DEL_EMPLEADO);

    private static final String COMISIONES = """
            SELECT SUM(ISNULL(nm.ValorDevengado, 0)) AS comision
            FROM dbo.Nomina nm
            INNER JOIN dbo.Concepto c ON nm.IdConcepto = c.Id
            WHERE %s AND nm.IdConcepto IN (7, 102, 113)
            HAVING COUNT(*) > 0
            """.formatted(NOMINA_DEL_EMPLEADO);

    private static final String HORAS_EXTRA = """
            WITH sup AS (%s)
            SELECT NULL AS horainicio, NULL AS horafin,
                   SUM(ISNULL(nm.HoraBaseLiq, 0)) AS cantidad,
                   CASE nm.IdConcepto WHEN 2 THEN 25 WHEN 4 THEN 75 WHEN 5 THEN 80 WHEN 6 THEN 35
                                      WHEN 8 THEN 105 WHEN 9 THEN 155 WHEN 11 THEN 115 WHEN 260 THEN 90 END AS porcentaje,
                   CASE nm.IdConcepto WHEN 2 THEN 1 WHEN 4 THEN 2 WHEN 5 THEN 5 WHEN 6 THEN 3
                                      WHEN 8 THEN 4 WHEN 9 THEN 6 WHEN 11 THEN 7 WHEN 260 THEN 5 END AS tipoher,
                   SUM(ISNULL(nm.ValorDevengado, 0)) AS pago
            FROM dbo.Nomina nm
            INNER JOIN sup t ON nm.IdConcepto = t.AbreviadoConcepto
            WHERE %s
            GROUP BY nm.IdConcepto, t.PorcenAplica
            """.formatted(CONCEPTOS_SUPLEMENTARIOS, NOMINA_DEL_EMPLEADO);

    private static final String OTROS_CONCEPTOS = """
            SELECT c.Nombre AS descripcionconcepto, SUM(ISNULL(nm.ValorDevengado, 0)) AS pago,
                   CASE WHEN c.ConstituyeSalario = 'S' THEN 1 ELSE 2 END AS tipoconcepto
            FROM dbo.Nomina nm
            INNER JOIN dbo.Concepto c ON nm.IdConcepto = c.Id
            WHERE %s AND nm.ValorDevengado > 0
              AND nm.IdConcepto NOT IN (SELECT s.AbreviadoConcepto FROM (%s) s)
              AND nm.IdConcepto NOT IN (81, 222, 234)
              AND nm.IdConcepto NOT IN (SELECT ic.Id FROM dbo.Concepto ic WHERE ic.TipoConcepto = 'IC' OR nm.IdConcepto = 155)
              AND nm.IdConcepto NOT IN (15, 127, 39, 94, 95, 96, 100, 101, 108, 211, 253, 12, 1, 7, 102, 113,
                                        32, 37, 31, 79, 80, 85, 116, 208, 152, 153, 157, 120)
            GROUP BY nm.IdConcepto, c.Nombre, c.ConstituyeSalario
            """.formatted(NOMINA_DEL_EMPLEADO, CONCEPTOS_SUPLEMENTARIOS);

    private static final String AUXILIOS = """
            SELECT SUM(nm.ValorDevengado) AS pago, CASE WHEN c.ConstituyeSalario = 'S' THEN 1 ELSE 2 END AS tipoauxilio
            FROM dbo.Nomina nm
            INNER JOIN dbo.Concepto c ON nm.IdConcepto = c.Id
            WHERE %s AND nm.ValorDevengado > 0 AND nm.IdConcepto IN (79, 80, 85, 116, 208)
            GROUP BY nm.IdConcepto, c.Nombre, c.ConstituyeSalario
            """.formatted(NOMINA_DEL_EMPLEADO);

    private static final String LICENCIAS = """
            SELECT NULL AS fechainicio, NULL AS fechafin, SUM(nm.Cantidad) AS cantidad, SUM(nm.ValorDevengado) AS pago,
                   CASE nm.IdConcepto WHEN 152 THEN 1 WHEN 153 THEN 2 WHEN 157 THEN 3 END AS tipolicencia
            FROM dbo.Nomina nm
            INNER JOIN dbo.Concepto c ON nm.IdConcepto = c.Id
            WHERE %s AND nm.ValorDevengado > 0 AND nm.IdConcepto IN (152, 153, 157)
            GROUP BY nm.IdConcepto, c.Nombre, c.ConstituyeSalario
            """.formatted(NOMINA_DEL_EMPLEADO);

    /**
     * #nel_deducciones. La segunda parte es la fila en ceros que el procedimiento agrega cuando el
     * empleado tiene filas sin deducción: hace que las categorías sin conceptos queden en 0 y no en NULL.
     */
    private static final String DEDUCCIONES = """
            SELECT SUM(x.pension_voluntaria) AS pensionvoluntaria, SUM(x.rete_fte) AS retencionfuente, SUM(x.afc) AS afc,
                   SUM(x.cooperativas) AS cooperativa, SUM(x.embargo_fiscal) AS embargofiscal, NULL AS plancomplementarios,
                   SUM(x.educacion) AS educacion, NULL AS reintegro, SUM(x.deuda) AS deuda
            FROM (
                SELECT CASE WHEN nm.IdConcepto IN (77) THEN SUM(nm.ValorDeducido) END AS pension_voluntaria,
                       CASE WHEN nm.IdConcepto IN (51, 149) THEN SUM(nm.ValorDeducido) END AS rete_fte,
                       CASE WHEN nm.IdConcepto IN (121) THEN SUM(nm.ValorDeducido) END AS afc,
                       CASE WHEN nm.IdConcepto IN (135, 189, 52) THEN SUM(nm.ValorDeducido) END AS cooperativas,
                       CASE WHEN nm.IdConcepto IN (60, 195, 202, 90) THEN SUM(nm.ValorDeducido) END AS embargo_fiscal,
                       CASE WHEN nm.IdConcepto IN (56, 119) THEN SUM(nm.ValorDeducido) END AS educacion,
                       CASE WHEN nm.IdConcepto IN (53, 130, 40, 261) THEN SUM(nm.ValorDeducido) END AS deuda
                FROM dbo.Nomina nm
                INNER JOIN dbo.Concepto c ON nm.IdConcepto = c.Id
                WHERE %s
                GROUP BY nm.IdConcepto, c.Nombre, c.ConstituyeSalario
                UNION ALL
                SELECT 0, 0, 0, 0, 0, 0, 0
                WHERE EXISTS (SELECT 1 FROM dbo.Nomina nm WHERE %s AND ISNULL(nm.ValorDeducido, 0) = 0 AND nm.Afecta = 'E')
            ) x
            HAVING COUNT(*) > 0
            """.formatted(DEDUCCIONES_DEL_EMPLEADO, NOMINA_DEL_EMPLEADO);

    private static final String FONDO_PENSION = """
            SELECT 4 AS porcentaje, SUM(nm.ValorDeducido) AS deduccion
            FROM dbo.Nomina nm WHERE %s AND nm.IdConcepto IN (68)
            HAVING COUNT(*) > 0
            """.formatted(DEDUCCIONES_DEL_EMPLEADO);

    private static final String LIBRANZAS = """
            SELECT 'LIBRANZAS' AS descripcion, SUM(nm.ValorDeducido) AS deduccion
            FROM dbo.Nomina nm
            INNER JOIN dbo.Concepto c ON nm.IdConcepto = c.Id
            WHERE %s AND nm.IdConcepto IN (132, 133)
            HAVING COUNT(*) > 0
            """.formatted(DEDUCCIONES_DEL_EMPLEADO);

    private static final String SALUD = """
            SELECT 4 AS porcentaje, SUM(nm.ValorDeducido) AS deduccion
            FROM dbo.Nomina nm WHERE %s AND nm.IdConcepto IN (67)
            HAVING COUNT(*) > 0
            """.formatted(DEDUCCIONES_DEL_EMPLEADO);

    private static final String PAGOS_TERCEROS = """
            SELECT SUM(nm.ValorDeducido) AS pagosterceros
            FROM dbo.Nomina nm WHERE %s AND nm.IdConcepto IN (218, 212, 107)
            HAVING COUNT(*) > 0
            """.formatted(DEDUCCIONES_DEL_EMPLEADO);

    private static final String FONDO_SOLIDARIDAD = """
            SELECT CONVERT(DECIMAL(10, 2), SUM(ISNULL(x.porcentaje, 0))) AS porcentaje,
                   SUM(ISNULL(x.deduccion, 0)) AS deduccionsp,
                   CONVERT(DECIMAL(10, 2), SUM(ISNULL(x.porcentajesub, 0))) AS porcentajesub,
                   SUM(ISNULL(x.deduccionsub, 0)) AS deduccionsub
            FROM (SELECT CASE WHEN nm.IdConcepto = 69 THEN nm.ValorDeducido END AS deduccion,
                         CASE WHEN nm.IdConcepto = 69 THEN nm.ValorDeducido * 100 / nm.SueldoBase END AS porcentaje,
                         CASE WHEN nm.IdConcepto = 115 THEN nm.ValorDeducido END AS deduccionsub,
                         CASE WHEN nm.IdConcepto = 115 THEN nm.ValorDeducido * 100 / nm.SueldoBase END AS porcentajesub
                  FROM dbo.Nomina nm WHERE %s AND nm.IdConcepto IN (69, 115)) x
            HAVING COUNT(*) > 0
            """.formatted(DEDUCCIONES_DEL_EMPLEADO);

    private static final String OTRAS_DEDUCCIONES = """
            SELECT SUM(nm.ValorDeducido) AS otradeduccion
            FROM dbo.Nomina nm
            WHERE %s AND nm.IdConcepto NOT IN (77, 51, 149, 121, 135, 189, 52, 60, 195, 202, 90, 56, 119, 53, 261, 130,
                                               40, 68, 132, 133, 67, 218, 212, 107, 69, 115)
            HAVING COUNT(*) > 0
            """.formatted(DEDUCCIONES_DEL_EMPLEADO);
}
