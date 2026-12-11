-- Noviembre de 2026. Empleado 101: un poco de todo. Empleado 102: deducciones mayores que lo devengado.
INSERT INTO dbo.TipoContratos VALUES (1, '1', 'N', 1);
INSERT INTO dbo.Contratos VALUES (1, 10, 1, '2020-01-15', NULL, 1800000), (2, 10, 1, '2024-03-01', NULL, 2000000),
                                 (3, 20, 1, '2026-11-10', NULL, 1500000);
INSERT INTO dbo.Empleados VALUES
    (101, 1, 1, '0012345678', '04', 13, '1094000001', 'Gomez', '', 'Ana', 'Maria', '63', '001', 'Centro', 'Cll 16 15-22'),
    (102, 2, 3, NULL, '00', 51, 'PE123', 'Ruiz', 'Lopez', 'Juan', NULL, '63', '001', 'Norte', 'Cra 1');
INSERT INTO dbo.Concepto VALUES
    (1, 'Sueldo', 'DV', 'S'), (2, 'Hora extra diurna', 'DV', 'S'), (7, 'Comisiones', 'DV', 'S'),
    (12, 'Auxilio de transporte', 'DV', 'N'), (13, 'Incapacidad general', 'IC', 'S'), (39, 'Bonificación', 'DV', 'S'),
    (94, 'Bonificación no salarial', 'DV', 'N'), (79, 'Auxilio de alimentación', 'DV', 'N'),
    (152, 'Licencia de maternidad', 'DV', 'S'), (500, 'Prima técnica', 'DV', 'S'),
    (51, 'Retención en la fuente', 'DD', 'N'), (67, 'Salud', 'DD', 'N'), (68, 'Pensión', 'DD', 'N'),
    (69, 'Fondo de solidaridad', 'DD', 'N'), (115, 'Fondo de subsistencia', 'DD', 'N'), (132, 'Libranza', 'DD', 'N'),
    (999, 'Descuento varios', 'DD', 'N');
INSERT INTO dbo.Novedades VALUES (1, '2026-11-03', '2026-11-05', NULL, NULL);
INSERT INTO dbo.Programacion_Consolidado_Mes VALUES (2026, 11, 2, 25), (2026, 11, 1, 100);
INSERT INTO dbo.EstructuraAportes VALUES (2026, 11, 101, '30', '30'), (2026, 11, 102, '0', '21');
INSERT INTO dbo.EstructuraTransferencia VALUES (2026, '11', 101, 'N', '2026-11-15 10:00'), (2026, '11', 101, 'N', '2026-11-30 09:30'),
                                               (2026, '11', 101, 'P', '2026-12-05');
INSERT INTO dbo.EstructuraTransferenciaDaviPlata VALUES (2026, '11', 102, '2026-11-29 08:00');
INSERT INTO dbo.CausacionPrueba VALUES (2026, 11, 101, 'VAC', 90000), (2026, 11, 101, 'CES', 180000),
    (2026, 11, 101, 'CES_I', 1800), (2026, 11, 101, 'PRI', 170000), (2026, 11, 101, 'PRI_C', 30);

-- Columnas: Anio, Mes, IdEmpleado, IdContrato, IdConcepto, IdNovedad, Estado, Afecta, ClaseLiq, Cantidad, HoraBaseLiq,
--           ValorDevengado, ValorDeducido, SueldoBase
INSERT INTO dbo.Nomina (Anio, Mes, IdEmpleado, IdContrato, IdConcepto, IdNovedad, Estado, Afecta, ClaseLiq, Cantidad,
                        HoraBaseLiq, ValorDevengado, ValorDeducido, SueldoBase) VALUES
    (2026, 11, 101, 10, 1, NULL, 'A', 'E', 'N', 30, 0, 2000000, 0, 2000000),
    (2026, 11, 101, 10, 12, NULL, 'A', 'E', 'N', 30, 0, 200000, 0, 2000000),
    (2026, 11, 101, 10, 2, NULL, 'A', 'E', 'N', 0, 10, 104167, 0, 2000000),
    (2026, 11, 101, 10, 7, NULL, 'A', 'E', 'N', 0, 0, 50000, 0, 2000000),
    (2026, 11, 101, 10, 39, NULL, 'A', 'E', 'N', 0, 0, 30000, 0, 2000000),
    (2026, 11, 101, 10, 94, NULL, 'A', 'E', 'N', 0, 0, 20000, 0, 2000000),
    (2026, 11, 101, 10, 79, NULL, 'A', 'E', 'N', 0, 0, 15000, 0, 2000000),
    (2026, 11, 101, 10, 152, NULL, 'A', 'E', 'N', 2, 0, 133333, 0, 2000000),
    (2026, 11, 101, 10, 13, 1, 'A', 'E', 'N', 3, 0, 200000, 0, 2000000),
    (2026, 11, 101, 10, 500, NULL, 'A', 'E', 'N', 0, 0, 10000, 0, 2000000),
    (2026, 11, 101, 10, 67, NULL, 'A', 'E', 'N', 0, 0, 0, 80000, 2000000),
    (2026, 11, 101, 10, 68, NULL, 'A', 'E', 'N', 0, 0, 0, 80000, 2000000),
    (2026, 11, 101, 10, 69, NULL, 'A', 'E', 'N', 0, 0, 0, 10000, 2000000),
    (2026, 11, 101, 10, 115, NULL, 'A', 'E', 'N', 0, 0, 0, 10000, 2000000),
    (2026, 11, 101, 10, 132, NULL, 'A', 'E', 'N', 0, 0, 0, 50000, 2000000),
    (2026, 11, 101, 10, 51, NULL, 'A', 'E', 'N', 0, 0, 0, 25000, 2000000),
    (2026, 11, 101, 10, 999, NULL, 'A', 'E', 'N', 0, 0, 0, 5000, 2000000),
    -- No cuentan: anulada y de otro mes.
    (2026, 11, 101, 10, 1, NULL, 'X', 'E', 'N', 30, 0, 999999, 0, 2000000),
    (2026, 10, 101, 10, 1, NULL, 'A', 'E', 'N', 30, 0, 1900000, 0, 2000000),
    -- 102: ingresó el 10 de noviembre, devengó 1.000.000 y le descontaron 1.200.000.
    (2026, 11, 102, 20, 1, NULL, 'A', 'E', 'N', 21, 0, 1000000, 0, 1500000),
    (2026, 11, 102, 20, 999, NULL, 'A', 'E', 'N', 0, 0, 0, 1200000, 1500000);
