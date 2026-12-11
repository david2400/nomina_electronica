-- Tablas propias del servicio en MySQL (compatible con 5.7 y 8).
-- Solicitudes de generación de nómina electrónica y sus empleados.
-- Regla principal: solo una solicitud activa (PENDIENTE o EN_PROCESO) a la vez. La garantiza el
-- índice único sobre `activa`: vale 1 mientras está activa y NULL al terminar (MySQL permite varios NULL).
-- Nota: MySQL 5.7 no hace cumplir los CHECK; se dejan como documentación y se cumplen desde MySQL 8.0.16.

CREATE TABLE solicitud (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    anio            INT           NOT NULL,
    mes             INT           NOT NULL,
    tipo            VARCHAR(20)   NOT NULL,
    estado          VARCHAR(30)   NOT NULL,
    activa          BIT(1)        NULL,
    solicitante     VARCHAR(100)  NOT NULL,
    total           INT           NOT NULL DEFAULT 0,
    procesados      INT           NOT NULL DEFAULT 0,
    con_errores     INT           NOT NULL DEFAULT 0,
    etapa           VARCHAR(100)  NULL,
    mensaje_error   VARCHAR(2000) NULL,
    fecha_creacion  DATETIME(3)   NOT NULL,
    fecha_inicio    DATETIME(3)   NULL,
    fecha_fin       DATETIME(3)   NULL,
    ultimo_avance   DATETIME(3)   NULL,
    CONSTRAINT pk_solicitud PRIMARY KEY (id),
    CONSTRAINT ux_solicitud_una_activa UNIQUE (activa),
    CONSTRAINT ck_solicitud_mes CHECK (mes BETWEEN 1 AND 12),
    CONSTRAINT ck_solicitud_tipo CHECK (tipo IN ('INDIVIDUAL', 'MASIVA', 'ENVIO')),
    CONSTRAINT ck_solicitud_estado CHECK (estado IN ('PENDIENTE', 'EN_PROCESO', 'TERMINADA', 'TERMINADA_CON_ERRORES', 'FALLIDA'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE INDEX ix_solicitud_periodo ON solicitud (anio, mes, fecha_creacion);

CREATE TABLE solicitud_empleado (
    solicitud_id  BIGINT        NOT NULL,
    empleado      VARCHAR(20)   NOT NULL,
    estado        VARCHAR(20)   NOT NULL DEFAULT 'PENDIENTE',
    mensaje       VARCHAR(1000) NULL,
    fecha_fin     DATETIME(3)   NULL,
    CONSTRAINT pk_solicitud_empleado PRIMARY KEY (solicitud_id, empleado),
    CONSTRAINT fk_solicitud_empleado_solicitud FOREIGN KEY (solicitud_id) REFERENCES solicitud (id),
    CONSTRAINT ck_solicitud_empleado_estado CHECK (estado IN ('PENDIENTE', 'PROCESADO', 'CON_ERRORES'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Turnos: una fila por operación que debe hacerse de a una. Se bloquea con SELECT ... FOR UPDATE.
CREATE TABLE turno (
    nombre  VARCHAR(50) NOT NULL,
    CONSTRAINT pk_turno PRIMARY KEY (nombre)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

INSERT INTO turno (nombre) VALUES ('crear_solicitud');
