-- Copia mínima de las tablas nel_* de NOMINAEL para pruebas. Tipos supuestos, no los reales.
-- Solo se ejecuta en una base de prueba marcada con dbo.zz_base_de_prueba_nomina_electronica.
IF OBJECT_ID('dbo.zz_base_de_prueba_nomina_electronica') IS NULL
    CREATE TABLE dbo.zz_base_de_prueba_nomina_electronica (creada DATETIME NOT NULL DEFAULT GETDATE());
GO
DROP TABLE IF EXISTS dbo.tipo_nota_documento, dbo.nel_respuestaenvio, dbo.nel_nominaamodificar, dbo.nel_incapacidad, dbo.nel_vacaciones, dbo.nel_bonificacion, dbo.nel_transporte, dbo.nel_basico, dbo.listacomisiones, dbo.nel_her, dbo.nel_otroconcepto, dbo.nel_cesantias, dbo.nel_auxilio, dbo.nel_licencia, dbo.nel_primas, dbo.nel_fondopension, dbo.nel_libranza, dbo.nel_salud, dbo.listapagosterceros, dbo.nel_fondosp, dbo.listaotrasdeducciones, dbo.nel_informaciongeneral, dbo.nel_numerosecuenciaxml, dbo.nel_periodo, dbo.listafechapago, dbo.nel_pago, dbo.nel_lugargeneracionxml, dbo.nel_trabajador, dbo.nel_devengados, dbo.nel_deducciones, dbo.nel_cabezadocumento, dbo.listanotas;
GO
CREATE TABLE dbo.nel_informaciongeneral (
    cod_numero_nomina VARCHAR(70) NOT NULL,
    fechagen VARCHAR(10) NULL,
    horagen VARCHAR(8) NULL,
    periodonomina DECIMAL(18, 2) NULL,
    tipomoneda NVARCHAR(300) NULL);
CREATE TABLE dbo.nel_numerosecuenciaxml (
    cod_numero_nomina VARCHAR(70) NOT NULL,
    consecutivo INT NULL,
    prefijo NVARCHAR(300) NULL);
CREATE TABLE dbo.nel_periodo (
    cod_numero_nomina VARCHAR(70) NOT NULL,
    fechagen VARCHAR(10) NULL,
    fechaingreso DATE NULL,
    fecharetiro DATE NULL,
    fechaliquidacioninicio DATE NULL,
    fechaliquidacionfin DATE NULL,
    tiempolaborado DECIMAL(18, 2) NULL);
CREATE TABLE dbo.listafechapago (
    cod_numero_nomina VARCHAR(70) NOT NULL,
    fechapago DATE NULL);
CREATE TABLE dbo.nel_pago (
    cod_numero_nomina VARCHAR(70) NOT NULL,
    forma DECIMAL(18, 2) NULL,
    metodo DECIMAL(18, 2) NULL,
    tipocuenta NVARCHAR(300) NULL,
    banco NVARCHAR(300) NULL,
    numerocuenta NVARCHAR(300) NULL);
CREATE TABLE dbo.nel_lugargeneracionxml (
    cod_numero_nomina VARCHAR(70) NOT NULL,
    pais NVARCHAR(300) NULL,
    departamentoestado NVARCHAR(300) NULL,
    municipiociudad NVARCHAR(300) NULL,
    idioma NVARCHAR(300) NULL);
CREATE TABLE dbo.nel_trabajador (
    cod_numero_nomina VARCHAR(70) NOT NULL,
    tipotrabajador NVARCHAR(300) NULL,
    subtipotrabajador NVARCHAR(300) NULL,
    altoriesgopension DECIMAL(18, 2) NULL,
    tipodocumento DECIMAL(18, 2) NULL,
    numerodocumento NVARCHAR(300) NULL,
    primerapellido NVARCHAR(300) NULL,
    segundoapellido NVARCHAR(300) NULL,
    primernombre NVARCHAR(300) NULL,
    otrosnombres NVARCHAR(300) NULL,
    lugartrabajopais NVARCHAR(300) NULL,
    lugartrabajodepartamentoestado NVARCHAR(300) NULL,
    lugartrabajomunicipiociudad NVARCHAR(300) NULL,
    lugartrabajodireccion NVARCHAR(300) NULL,
    salariointegral DECIMAL(18, 2) NULL,
    tipocontrato DECIMAL(18, 2) NULL,
    sueldo DECIMAL(18, 2) NULL,
    codigotrabajador DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_devengados (
    cod_devengado INT IDENTITY PRIMARY KEY,
    cod_numero_nomina VARCHAR(70) NOT NULL,
    dotacion DECIMAL(18, 2) NULL,
    apoyosost DECIMAL(18, 2) NULL,
    teletrabajo DECIMAL(18, 2) NULL,
    bonifretiro DECIMAL(18, 2) NULL,
    indemnizacion DECIMAL(18, 2) NULL,
    reintegro DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_incapacidad (
    cod_devengado INT NOT NULL,
    fechainicio DATE NULL,
    fechafin DATE NULL,
    cantidad DECIMAL(18, 2) NULL,
    pago DECIMAL(18, 2) NULL,
    tipo DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_vacaciones (
    cod_devengado INT NOT NULL,
    fechainicio DATE NULL,
    fechafin DATE NULL,
    cantidad DECIMAL(18, 2) NULL,
    tipovacacion DECIMAL(18, 2) NULL,
    pago DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_bonificacion (
    cod_devengado INT NOT NULL,
    pago DECIMAL(18, 2) NULL,
    tipobonificacion DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_transporte (
    cod_devengado INT NOT NULL,
    auxiliotransporte DECIMAL(18, 2) NULL,
    viaticomanutalojs DECIMAL(18, 2) NULL,
    viaticomanutalojns DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_basico (
    cod_devengado INT NOT NULL,
    diastrabajados DECIMAL(18, 2) NULL,
    sueldotrabajado DECIMAL(18, 2) NULL);
CREATE TABLE dbo.listacomisiones (
    cod_devengado INT NOT NULL,
    comision DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_her (
    cod_devengado INT NOT NULL,
    horainicio NVARCHAR(300) NULL,
    horafin NVARCHAR(300) NULL,
    cantidad DECIMAL(18, 2) NULL,
    porcentaje DECIMAL(18, 2) NULL,
    tipoher DECIMAL(18, 2) NULL,
    pago DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_otroconcepto (
    cod_devengado INT NOT NULL,
    descripcionconcepto NVARCHAR(300) NULL,
    pago DECIMAL(18, 2) NULL,
    tipoconcepto DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_cesantias (
    cod_devengado INT NOT NULL,
    pago DECIMAL(18, 2) NULL,
    porcentaje DECIMAL(18, 2) NULL,
    pagointereses DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_auxilio (
    cod_devengado INT NOT NULL,
    pago DECIMAL(18, 2) NULL,
    tipoauxilio DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_licencia (
    cod_devengado INT NOT NULL,
    fechainicio DATE NULL,
    fechafin DATE NULL,
    cantidad DECIMAL(18, 2) NULL,
    pago DECIMAL(18, 2) NULL,
    tipolicencia DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_primas (
    cod_devengado INT NOT NULL,
    cantidad DECIMAL(18, 2) NULL,
    pago DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_deducciones (
    cod_deduccion INT IDENTITY PRIMARY KEY,
    cod_numero_nomina VARCHAR(70) NOT NULL,
    pensionvoluntaria DECIMAL(18, 2) NULL,
    retencionfuente DECIMAL(18, 2) NULL,
    afc DECIMAL(18, 2) NULL,
    cooperativa DECIMAL(18, 2) NULL,
    embargofiscal DECIMAL(18, 2) NULL,
    plancomplementarios DECIMAL(18, 2) NULL,
    educacion DECIMAL(18, 2) NULL,
    reintegro DECIMAL(18, 2) NULL,
    deuda DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_fondopension (
    cod_deduccion INT NOT NULL,
    porcentaje DECIMAL(18, 2) NULL,
    deduccion DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_libranza (
    cod_deduccion INT NOT NULL,
    descripcion NVARCHAR(300) NULL,
    deduccion DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_salud (
    cod_deduccion INT NOT NULL,
    porcentaje DECIMAL(18, 2) NULL,
    deduccion DECIMAL(18, 2) NULL);
CREATE TABLE dbo.listapagosterceros (
    cod_devengado INT NULL,
    cod_deduccion INT NOT NULL,
    pagosterceros DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_fondosp (
    cod_deduccion INT NOT NULL,
    porcentaje DECIMAL(18, 2) NULL,
    deduccionsp DECIMAL(18, 2) NULL,
    porcentajesub DECIMAL(18, 2) NULL,
    deduccionsub DECIMAL(18, 2) NULL);
CREATE TABLE dbo.listaotrasdeducciones (
    cod_deduccion INT NOT NULL,
    otradeduccion DECIMAL(18, 2) NULL);
CREATE TABLE dbo.nel_cabezadocumento (
    cod_numero_nomina VARCHAR(70) NOT NULL,
    tipodocumento INT NULL,
    tiponotadocumento INT NULL,
    almacenamiento DECIMAL(18, 2) NULL,
    redondeo DECIMAL(18, 2) NULL,
    devengadostotal DECIMAL(18, 2) NULL,
    deduccionestotal DECIMAL(18, 2) NULL,
    comprobantetotal DECIMAL(18, 2) NULL);
CREATE TABLE dbo.listanotas (
    cod_numero_nomina VARCHAR(70) NOT NULL,
    notas NVARCHAR(300) NULL);
GO
CREATE TABLE dbo.tipo_nota_documento (orden INT NOT NULL, tipo_documento INT NOT NULL);
INSERT INTO dbo.tipo_nota_documento VALUES (0, 1), (1, 2), (2, 2);
GO
CREATE TABLE dbo.nel_respuestaenvio (cod_numero_nomina VARCHAR(70) NOT NULL, codigoRespuesta INT NULL, cune VARCHAR(200) NULL);
CREATE TABLE dbo.nel_nominaamodificar (cod_nominaamodificar VARCHAR(70), cod_numero_nomina VARCHAR(70), numeropred VARCHAR(50),
    cunepred VARCHAR(200), fechagenpred VARCHAR(10));
GO
