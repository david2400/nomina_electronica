-- Registro de nómina electrónica: uno por empleado y periodo, con todas sus versiones.
CREATE TABLE registro (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    anio                 INT          NOT NULL,
    mes                  INT          NOT NULL,
    empleado             VARCHAR(20)  NOT NULL,
    estado               VARCHAR(20)  NOT NULL,
    version_vigente      INT          NOT NULL,
    version_enviada      INT          NULL,
    fecha_creacion       DATETIME(3)  NOT NULL,
    fecha_actualizacion  DATETIME(3)  NOT NULL,
    CONSTRAINT pk_registro PRIMARY KEY (id),
    CONSTRAINT uq_registro_periodo_empleado UNIQUE (anio, mes, empleado),
    CONSTRAINT ck_registro_estado CHECK (estado IN ('LISTO', 'CON_OBSERVACIONES', 'ENVIADO', 'ACEPTADO', 'RECHAZADO'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Cada versión calculada. contenido = secciones con los nombres de tablas y columnas de NOMINAEL.
CREATE TABLE registro_version (
    registro_id    BIGINT       NOT NULL,
    version        INT          NOT NULL,
    huella         CHAR(64)     NOT NULL,
    contenido      JSON         NOT NULL,
    solicitud_id   BIGINT       NULL,
    fecha          DATETIME(3)  NOT NULL,
    CONSTRAINT pk_registro_version PRIMARY KEY (registro_id, version),
    CONSTRAINT fk_registro_version_registro FOREIGN KEY (registro_id) REFERENCES registro (id) ON DELETE CASCADE,
    CONSTRAINT fk_registro_version_solicitud FOREIGN KEY (solicitud_id) REFERENCES solicitud (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Observaciones: fallas y diferencias encontradas en cualquier etapa.
CREATE TABLE observacion (
    id            BIGINT         NOT NULL AUTO_INCREMENT,
    solicitud_id  BIGINT         NULL,
    anio          INT            NOT NULL,
    mes           INT            NOT NULL,
    empleado      VARCHAR(20)    NULL,
    etapa         VARCHAR(50)    NOT NULL,
    tipo          VARCHAR(30)    NOT NULL,
    mensaje       VARCHAR(4000)  NOT NULL,
    fecha         DATETIME(3)    NOT NULL,
    CONSTRAINT pk_observacion PRIMARY KEY (id),
    CONSTRAINT fk_observacion_solicitud FOREIGN KEY (solicitud_id) REFERENCES solicitud (id),
    CONSTRAINT ck_observacion_tipo CHECK (tipo IN ('CALCULO', 'VALIDACION', 'DIFERENCIA_EN_ENVIADO', 'ERROR_INESPERADO', 'ENVIO'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE INDEX ix_observacion_solicitud ON observacion (solicitud_id, empleado);
CREATE INDEX ix_observacion_periodo ON observacion (anio, mes, empleado);
