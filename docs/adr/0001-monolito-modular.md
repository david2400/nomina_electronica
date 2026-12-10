# 0001. Monolito modular con Spring Modulith

Fecha: 2026-12-10 · Estado: aceptada

## Decisión
Un solo servicio Spring Boot organizado por módulos de negocio (solicitud, calculo, registro,
validacion, observacion, parametrizacion, envio y compartido). Spring Modulith verifica en las
pruebas que ningún módulo use clases internas de otro.

## Por qué
- Volumen de 700 a 1000 empleados por periodo y una solicitud a la vez: un solo servicio basta.
- Cada módulo se cambia y se prueba por separado; si hiciera falta, se puede extraer después.
- Solo el módulo envio toca NOMINAEL; la regla se comprueba sola en cada compilación de pruebas.

## Descartado
- Organización por capas (controllers/services/repositories): mezcla todo el negocio en cada carpeta.
- Varios proyectos Maven o microservicios: más costo de mantenimiento sin beneficio a este volumen.
