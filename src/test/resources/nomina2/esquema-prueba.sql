-- Copia mínima de NOMINA2 para probar el cálculo. Solo las columnas que usa el procedimiento;
-- los tipos son supuestos razonables, no la estructura real. Se ejecuta SOLO en una base de prueba
-- marcada con dbo.zz_base_de_prueba_nomina_electronica (la prueba lo verifica antes).
IF OBJECT_ID('dbo.zz_base_de_prueba_nomina_electronica') IS NULL
    CREATE TABLE dbo.zz_base_de_prueba_nomina_electronica (creada DATETIME NOT NULL DEFAULT GETDATE());
GO
DROP FUNCTION IF EXISTS dbo.FC_ULT_CONTRATO_POR_ID;
DROP FUNCTION IF EXISTS dbo.FC_CAUSACION_FUNCIONARIO;
DROP TABLE IF EXISTS dbo.Nomina, dbo.Contratos, dbo.Empleados, dbo.TipoContratos, dbo.Concepto, dbo.Novedades,
    dbo.EstructuraAportes, dbo.EstructuraTransferencia, dbo.EstructuraTransferenciaDaviPlata, dbo.PagosTesoreria,
    dbo.Programacion_Consolidado_Mes, dbo.CausacionPrueba;
GO
CREATE TABLE dbo.Nomina (
    Id INT IDENTITY PRIMARY KEY, Anio INT, Mes INT, IdEmpleado INT, IdContrato INT, IdConcepto INT, IdNovedad INT NULL,
    Estado CHAR(1), Afecta CHAR(1), ClaseLiq CHAR(1), Cantidad DECIMAL(18, 2), HoraBaseLiq DECIMAL(18, 2),
    ValorDevengado DECIMAL(18, 2), ValorDeducido DECIMAL(18, 2), SueldoBase DECIMAL(18, 2));
CREATE TABLE dbo.Contratos (
    Consec INT PRIMARY KEY, Id INT, IdTipoContrato INT, FecIni DATETIME, FecRetiro DATETIME NULL, Salario DECIMAL(18, 2));
CREATE TABLE dbo.Empleados (
    Id INT PRIMARY KEY, IdFrecuenciaPago INT, TipoEmpleado INT, CuentaAhorros VARCHAR(30), SubtipoCotizante VARCHAR(2),
    IdTipoIdentificacion INT, NroIdentificacion VARCHAR(20), Ape1 VARCHAR(50), Ape2 VARCHAR(50), Nom1 VARCHAR(50),
    Nom2 VARCHAR(50), IdDptoLabora VARCHAR(5), IdCiudadLabora VARCHAR(5), Barrio VARCHAR(50), DirResidencia VARCHAR(100));
CREATE TABLE dbo.TipoContratos (Id INT PRIMARY KEY, IdEstructura VARCHAR(5), SalarioIntegral CHAR(1), TipoNomElectronica INT);
CREATE TABLE dbo.Concepto (Id INT PRIMARY KEY, Nombre VARCHAR(100), TipoConcepto VARCHAR(5), ConstituyeSalario CHAR(1));
CREATE TABLE dbo.Novedades (Id INT PRIMARY KEY, FecIniICReal DATETIME, FecFinICReal DATETIME, FecIni DATETIME, FecFin DATETIME);
CREATE TABLE dbo.EstructuraAportes (ANIO INT, MES INT, IdEmpleado INT, NRO_DIAS_COTI_SALUD VARCHAR(2), NRO_DIAS_COTI_AFP VARCHAR(2));
CREATE TABLE dbo.EstructuraTransferencia (ANIO INT, MES VARCHAR(2), IDEMPLEADO INT, CLASE_LIQ CHAR(1), FECHA_GENERACION DATETIME);
CREATE TABLE dbo.EstructuraTransferenciaDaviPlata (ANIO INT, MES VARCHAR(2), IDEMPLEADO INT, FECHA_GENERACION DATETIME);
CREATE TABLE dbo.PagosTesoreria (ANIO INT, MES INT, IDEMPLEADO INT);
CREATE TABLE dbo.Programacion_Consolidado_Mes (Anio INT, Mes INT, AbreviadoConcepto INT, PorcenAplica DECIMAL(9, 2));
CREATE TABLE dbo.CausacionPrueba (Anio INT, Mes INT, IdEmpleado INT, Tipo VARCHAR(10), Valor DECIMAL(18, 2));
GO
-- Contrato vigente = el de mayor consecutivo para ese Id (supuesto para la prueba).
CREATE FUNCTION dbo.FC_ULT_CONTRATO_POR_ID (@id INT) RETURNS INT AS
BEGIN
    RETURN (SELECT MAX(Consec) FROM dbo.Contratos WHERE Id = @id);
END
GO
-- En NOMINA2 esta función calcula la causación; aquí devuelve lo que la prueba deja en CausacionPrueba.
CREATE FUNCTION dbo.FC_CAUSACION_FUNCIONARIO (@anio INT, @mes INT, @emp INT, @tipo VARCHAR(10)) RETURNS DECIMAL(18, 2) AS
BEGIN
    RETURN ISNULL((SELECT SUM(Valor) FROM dbo.CausacionPrueba
                   WHERE Anio = @anio AND Mes = @mes AND IdEmpleado = @emp AND Tipo = @tipo), 0);
END
GO
