# Servicio de nómina electrónica

Servicio Spring Boot que calcula, revisa y entrega la nómina electrónica. Corre en Ubuntu y usa tres bases:

| Base | Motor | Uso |
| --- | --- | --- |
| Del servicio (`nomina_electronica`) | MySQL 5.7 o superior | Solicitudes, registros con sus versiones y observaciones. Flyway crea y cambia las tablas. |
| NOMINA2 (192.168.0.7) | SQL Server | Solo lectura: de aquí sale la información para calcular. |
| NOMINAEL (192.168.0.6) | SQL Server | Solo se escribe al dar la orden de envío. No se crean objetos ahí. |

## Estructura

| Carpeta | Para qué |
| --- | --- |
| `src/main/java/.../solicitud` | Solicitudes, una a la vez, y avance en % |
| `src/main/java/.../calculo` | Cálculo de la nómina por empleado |
| `src/main/java/.../registro` | Registro de nómina electrónica y sus versiones |
| `src/main/java/.../validacion` | Reglas de revisión antes del envío |
| `src/main/java/.../observacion` | Fallas y diferencias encontradas |
| `src/main/java/.../parametrizacion` | Conceptos con sección, tipo DIAN, % y vigencia |
| `src/main/java/.../envio` | Escritura en NOMINAEL y flag del cron (único módulo que toca NOMINAEL) |
| `src/main/java/.../orquestacion` | Flujo por empleado: calcular, revisar, guardar o anotar, avance |
| `src/main/java/.../compartido` | Configuración y errores comunes |
| `src/main/resources/db/migration/servicio` | Migraciones Flyway de la base MySQL del servicio |
| `src/test/resources/casos` | Nóminas ya enviadas para comparar el cálculo |
| `docs/adr` | Decisiones de arquitectura |
| `sql/referencia` | Procedimiento actual y DDL de NOMINAEL, solo consulta |
| `deploy` | Servicio de systemd y ejemplo de variables de entorno |

Cada módulo tiene `api` (endpoints que llama PHP), `aplicacion` (casos de uso), `dominio` (reglas)
e `infraestructura` (base de datos). Solo el paquete raíz de un módulo es visible para los demás;
`ModularityTests` falla si alguien rompe esa regla.

## Ejecutar en desarrollo

Crear la base vacía en MySQL (`CREATE DATABASE nomina_electronica CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;`);
Flyway crea las tablas al arrancar. Definir `SERVICIO_DB_URL`, `SERVICIO_DB_USUARIO`, `SERVICIO_DB_CLAVE`,
`NOMINA2_URL`, `NOMINA2_USUARIO`, `NOMINA2_CLAVE`, `NOMINAEL_URL`, `NOMINAEL_USUARIO`, `NOMINAEL_CLAVE` y
`NOMINA_API_KEY`, o ponerlas en `config/local-secrets.properties` (no se sube a Git), y luego:

    ./mvnw spring-boot:run

## Pruebas

    ./mvnw test

Sin base de datos corren las pruebas de reglas y de módulos; las que necesitan bases se saltan.
Para correrlas todas, apuntar a bases de **prueba** (nunca producción): un MySQL vacío para el servicio
y un SQL Server que hace de NOMINAEL (ahí se crea `dbo.cron_envio_ne`):

    SERVICIO_TEST_URL="jdbc:mysql://localhost:3306/nomina_electronica?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Bogota"
    SERVICIO_TEST_USUARIO=root
    SERVICIO_TEST_CLAVE=...
    NOMINAEL_TEST_URL="jdbc:sqlserver://localhost:1433;databaseName=NOMINAEL;encrypt=true;trustServerCertificate=true"
    NOMINAEL_TEST_USUARIO=sa
    NOMINAEL_TEST_CLAVE=...

La prueba del cálculo usa además una base SQL Server **vacía** que hace de NOMINA2: crea ahí una copia
mínima de las tablas (`src/test/resources/nomina2`) y se niega a correr si encuentra `dbo.Nomina` sin
su tabla de marca, para no tocar nunca la NOMINA2 real:

    NOMINA2_TEST_URL="jdbc:sqlserver://localhost:1433;databaseName=NOMINA2_PRUEBA;encrypt=true;trustServerCertificate=true"
    NOMINA2_TEST_USUARIO=sa
    NOMINA2_TEST_CLAVE=...

## Cálculo

`calculo` es la copia del procedimiento `NOMINA_ELECTRONICA_GENERACION` para un solo empleado y sin
escribir nada: cada sección del registro sale de la misma consulta del procedimiento, filtrada por el
empleado, y usa las funciones que ya existen en NOMINA2 (`FC_ULT_CONTRATO_POR_ID` y
`FC_CAUSACION_FUNCIONARIO`). Los totales y la nota de comprobante negativo se calculan igual.
Lo que depende del momento o del tipo de envío (`fechagen`, `horagen`, `tipodocumento`,
`tiponotadocumento`, `nel_nominaamodificar`) se pone al publicar, para que recalcular sin cambios dé
la misma huella. Solo se calculan periodos desde enero de 2023.

Notas de MySQL 5.7: no hace cumplir los `CHECK` de las migraciones (el código valida igual), y
Hibernate avisa al arrancar que 5.7 ya no tiene soporte oficial. Como Hibernate solo valida las
tablas, no afecta, pero conviene pasar a MySQL 8 cuando se pueda.

## Parametrización (`/api/parametrizacion`, con `X-Api-Key`)

El cálculo ya no tiene listas de conceptos fijas: cada periodo usa las reglas vigentes en
`parametrizacion_concepto` (a qué sección va cada concepto de NOMINA2, con subtipo y porcentaje cuando
aplica) y los valores de `parametrizacion_parametro` (prefijo, moneda, lugar, porcentajes de salud y pensión,
datos de pago). La migración V4 los carga con exactamente las listas del procedimiento, vigentes desde
2023-01, así que el resultado no cambia. Lo que no tiene regla cae en "otros conceptos" (devengado) u "otras
deducciones" (deducción); `EXCLUIDO_DE_OTROS` saca un devengado de "otros" sin ponerlo en otra sección. Qué
se calcula y cómo sigue en el código; aquí solo se decide qué concepto va dónde y desde cuándo.

- `GET /api/parametrizacion?anio=2026&mes=7`: reglas y parámetros vigentes en el periodo.
- `GET /api/parametrizacion/catalogo`: secciones con sus subtipos y si llevan porcentaje, y los parámetros.
- `POST /api/parametrizacion/conceptos`: `{"concepto": 5, "destino": "HORA_EXTRA", "subtipo": "5",
  "porcentaje": 90, "anioDesde": 2026, "mesDesde": 7, "motivo": "...", "autor": "..."}`. Sin `destino`
  quita la regla desde ese periodo (el concepto pasa a "otros").
- `POST /api/parametrizacion/parametros`: `{"parametro": "PORCENTAJE_SALUD", "valor": "4", "anioDesde": ...,
  "mesDesde": ..., "motivo": "...", "autor": "..."}`.
- `GET /api/parametrizacion/conceptos/{concepto}/historial` y `/parametros/{parametro}/historial`.

Un cambio nunca edita ni borra: cierra la regla anterior el mes previo y agrega la nueva con autor y motivo.
Si ya hay una regla que empieza en ese mismo periodo, la nueva la corrige y la anterior queda anulada. No se
puede meter un cambio antes de una regla posterior, ni cambiar nada mientras corre una solicitud. Un cambio
hacia atrás afecta los meses ya generados la próxima vez que se generen (y si ya se enviaron, irán como nota
de ajuste).

## API de solicitudes (la llama PHP con la cabecera `X-Api-Key`)

| Método y ruta | Qué hace |
| --- | --- |
| `POST /api/solicitudes` | Registra la solicitud y responde `202` de inmediato. `409` si ya hay una en proceso. |
| `GET /api/solicitudes/activa` | Solicitud en curso con su porcentaje y etapa. `204` si no hay. |
| `GET /api/solicitudes/{id}` | Estado de una solicitud. El detalle por empleado aparece solo al terminar. |
| `GET /api/solicitudes?limite=20` | Últimas solicitudes. |
| `GET /api/observaciones?solicitudId=15` | Observaciones de una solicitud: errores de cálculo, de revisión y diferencias en registros ya enviados. |
| `GET /api/comparaciones/empleado?anio=2026&mes=5&empleado=101` | Compara el cálculo del servicio con lo que el procedimiento ya dejó en NOMINAEL para ese empleado: `IGUAL`, `DIFERENTE` (con las diferencias por tabla), `NO_ESTA_EN_NOMINAEL` o `ERROR_CALCULO`. Solo lee. |
| `GET /api/comparaciones/periodo?anio=2026&mes=5&limite=50` | Lo mismo para los primeros N empleados del mes (máximo 500): cuántos dan igual y qué tablas difieren más. |

Tipos de solicitud:

- `INDIVIDUAL`: calcula los empleados de la lista.
- `MASIVA`: calcula todos los empleados del periodo y borra los registros no enviados que ya no aplican.
- `ENVIO`: apaga el conector de Dispapeles (`cron_envio_ne.flag = 0`), publica en NOMINAEL cada registro
  `LISTO` (completo o nada) y lo marca `ENVIADO`. Al final, si publicó algo, pone el flag en 1 para que la
  tarea programada de PHP ejecute el conector. Sin lista envía todo lo listo del periodo; con lista, solo
  esos empleados. Si en NOMINAEL ya hay un documento con el mismo código, no lo toca: si es igual solo marca
  el registro y si es distinto lo deja como observación. El flag se queda en 1 hasta el siguiente `ENVIO`:
  generar no lo toca.

Nota de ajuste: si un registro ya enviado cambia al volver a generar, lo enviado no se toca; la versión
nueva queda como ajuste pendiente (con su observación). El siguiente `ENVIO` la publica como nota de
reemplazo, igual que el procedimiento con `TIPO_NOTA_DOCUMENTO = 1`: código original + `1`, tipo de
documento de la nota y `nel_nominaamodificar` con el número y el CUNE del original. Solo se envía si la
DIAN ya aceptó el original (respuesta 200 en `nel_respuestaenvio`); si no, queda esperando. Como en el
procedimiento, se admite un solo reemplazo por documento. Si la nómina vuelve a quedar como lo enviado
antes de mandar el ajuste, el ajuste se cancela solo.

Respuestas de la DIAN: `POST /api/respuestas-dian?anio=2026&mes=11` revisa los registros `ENVIADO` del
periodo con la respuesta de su último documento publicado (la nota de ajuste si la hay, si no el original)
en `nel_respuestaenvio`. Con 200 pasan a `ACEPTADO`; con otro código pasan a `RECHAZADO` y la fila de
respuesta completa queda en una observación (etapa `respuesta_dian`). Sin respuesta siguen `ENVIADO`. Solo
lee NOMINAEL y devuelve cuántos estaban enviados y cuáles se aceptaron o rechazaron. Cada `ENVIO` también lo
hace al empezar.

Nota de eliminación: `ELIMINACION` siempre lleva la lista de empleados (la eliminación la aprueba quien la
pide). Solo elimina documentos `ACEPTADO`: publica, como el procedimiento con `TIPO_NOTA_DOCUMENTO = 2`, el
documento completo de la última versión enviada con código original + `2`, tipo de documento de la nota y
`tiponotadocumento = 2`, sin `nel_nominaamodificar`. El registro queda `ELIMINACION_ENVIADA`; con respuesta
200 pasa a `ELIMINADO` y con otra vuelve a `ACEPTADO` con la respuesta en observaciones. El flag del conector
se maneja igual que en `ENVIO`. Una `MASIVA` que encuentra un empleado enviado o aceptado sin nómina en el
periodo lo deja como observación para que se pida la eliminación; un documento eliminado ya no guarda cálculos.

Reenvío de un rechazado: al volver a generar, el registro `RECHAZADO` pasa a `LISTO` (o `CON_OBSERVACIONES`)
con la versión corregida. El siguiente `ENVIO` borra de NOMINAEL, en una sola transacción, el documento
rechazado (las tablas `nel_*` y su fila en `nel_respuestaenvio`, que ya quedó en observaciones) y lo vuelve a
insertar con el mismo código. Si lo rechazado era la nota de ajuste, se reinserta como nota de ajuste. Nunca
reemplaza un documento sin respuesta o con respuesta 200. Un registro que ya se publicó no se elimina aunque
el empleado deje de aplicar en el periodo.

Ejemplo del cuerpo para 8 empleados:

    {"anio": 2026, "mes": 11, "tipo": "INDIVIDUAL", "solicitante": "david",
     "empleados": ["101", "102", "103", "104", "105", "106", "107", "108"]}

Para todo el periodo: `{"anio": 2026, "mes": 11, "tipo": "MASIVA", "solicitante": "david"}`.
