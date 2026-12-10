# Servicio de nómina electrónica

Servicio Spring Boot que calcula, revisa y entrega la nómina electrónica. Corre en Ubuntu,
usa NOMINA2 (192.168.0.7) para su información y escribe en NOMINAEL (192.168.0.6) solo al dar la orden de envío.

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
| `src/main/java/.../compartido` | Configuración y errores comunes |
| `src/main/resources/db/migration/nomina2` | Migraciones Flyway, solo NOMINA2 (esquema `ne`) |
| `src/test/resources/casos` | Nóminas ya enviadas para comparar el cálculo |
| `docs/adr` | Decisiones de arquitectura |
| `sql/referencia` | Procedimiento actual y DDL de NOMINAEL, solo consulta |
| `deploy` | Servicio de systemd y ejemplo de variables de entorno |

Cada módulo tiene `api` (endpoints que llama PHP), `aplicacion` (casos de uso), `dominio` (reglas)
e `infraestructura` (base de datos). Solo el paquete raíz de un módulo es visible para los demás;
`ModularityTests` falla si alguien rompe esa regla.

## Ejecutar en desarrollo

Definir `NOMINA2_URL`, `NOMINA2_USUARIO`, `NOMINA2_CLAVE`, `NOMINAEL_URL`, `NOMINAEL_USUARIO`
y `NOMINAEL_CLAVE` (o crear `src/main/resources/application-local.yaml`), y luego:

    ./mvnw spring-boot:run
