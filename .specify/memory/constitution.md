# Festiva Constitution

Esta constitución rige el apartado evaluado de Festiva: consulta de clientes, facturas y saldo con
microservicios y caché en Redis. DEBE indica una regla obligatoria; DEBERÍA, una recomendada.

## Core Principles

### I. Cada servicio es dueño de sus datos

- Cada microservicio DEBE usar solo su base y su usuario: `identity_db` con `identity_user` y
  `payment_db` con `payment_user`.
- Un servicio NO DEBE leer ni escribir la base de otro, ni tener claves foráneas hacia ella.
  `factura.cliente_id` es solo una referencia.
- Los datos de otro servicio DEBEN pedirse por HTTP, con timeout y con una respuesta clara cuando
  el otro servicio no responda.

**Razón**: si comparten base, dejan de ser microservicios independientes.

### II. Dinero exacto y pagos sin duplicados (NO NEGOCIABLE)

- Todo monto DEBE guardarse y calcularse en centavos enteros (`BIGINT`) con su moneda (`USD`).
  NO DEBEN usarse tipos de punto flotante para dinero.
- `POST /api/v1/pagos` DEBE exigir la cabecera `Idempotency-Key`. Repetir una solicitud con la
  misma clave NO DEBE registrar otro pago.
- Un pago NO DEBE superar el saldo de su factura, tampoco cuando llegan pagos simultáneos.
- El saldo de una factura es su total menos la suma de sus pagos. El saldo del cliente es la suma
  de los saldos de sus facturas no anuladas.

**Razón**: un error de redondeo o un doble clic cambia lo que una familia debe.

### III. Caché visible y coherente

- PostgreSQL es la fuente de verdad; Redis solo guarda copias temporales de las consultas.
- Toda clave de caché DEBE tener TTL y usar los nombres y tiempos definidos en `docs/alcance.md`.
- Todo GET con caché DEBE devolver la cabecera `X-Cache` con valor `HIT` o `MISS`.
- Registrar un pago DEBE borrar la caché de facturas y de saldo de ese cliente.

**Razón**: la evaluación debe mostrar la diferencia entre leer de Redis y de PostgreSQL, sin
enseñar saldos viejos después de un pago.

### IV. Secretos fuera del código

- Las contraseñas DEBEN llegar por variables de entorno desde `infra/.env`.
- Ninguna contraseña real DEBE aparecer en el código, en la documentación ni en Git. Solo se
  versiona `infra/.env.example`, sin valores reales.

**Razón**: lo que entra al historial de Git es difícil de borrar.

### V. Avance por partes comprobadas

- El trabajo DEBE avanzar una parte a la vez, en el orden de `docs/alcance.md`.
- Una parte está terminada solo cuando se ejecutó y se comprobó su criterio de la tabla
  "Plan por partes". NO DEBE empezarse la siguiente antes de eso.
- Cada parte DEBE dejar documentados los comandos de PowerShell para probarla y su resultado
  esperado.
- Las reglas de dinero, idempotencia, caché y fallas entre servicios DEBERÍAN tener pruebas
  automáticas. El docente no las exige: si falta una, la comprobación manual DEBE quedar documentada.

**Razón**: un error se encuentra más rápido en una parte pequeña que en el sistema completo.

### VI. Alcance pequeño y explicable

- Solo DEBE construirse lo definido en `docs/alcance.md` y en la especificación aprobada.
- Ante dos soluciones que cumplen lo mismo, DEBE elegirse la más simple.
- Nombres propios del dominio, comentarios, mensajes y README DEBEN estar en español.

**Razón**: los tres integrantes deben poder explicar cualquier parte en la evaluación.

### VII. Fallas visibles y demostrables

- El comportamiento al desconectar cada pieza (cada microservicio, PostgreSQL, Redis y el gateway)
  DEBE estar definido en la especificación y poder demostrarse apagando su contenedor.
- Una función cuya dependencia no responde DEBE terminar con un error claro que diga qué falta.
  NO DEBE inventar datos, quedarse esperando sin límite ni aparentar que funcionó.
- Las funciones que no dependen de la pieza apagada DEBEN seguir respondiendo.
- Al volver a encender la pieza, el sistema DEBE recuperarse sin cambiar código ni datos a mano.

**Razón**: el propósito de la evaluación es entender cómo dependen entre sí los microservicios,
como base para construir después el sistema completo.

## Stack y convenciones técnicas

- **Servicios**: Java 21, Spring Boot 3, Maven con `mvnw`, Spring Data JPA y Spring Data Redis
  con `RedisTemplate`.
- **Datos**: PostgreSQL 16 con migraciones Flyway, y Redis 7.
- **Entrada**: Spring Cloud Gateway, con límite de peticiones en Redis.
- **Ejecución**: Docker Compose en `infra/docker-compose.yml`, proyecto `festiva` y red
  `festiva-net`. Los archivos `infra/vm-*.yml` reparten las mismas piezas en máquinas virtuales y
  NO DEBEN cambiar su comportamiento.
- **Formatos**: ids UUID, fechas y horas en UTC, y número de factura con formato SRI
  `001-001-000000123`.
- **Estados**: los valores permitidos DEBEN validarse con `CHECK` en la base.
- **Puertos**: los definidos en `docs/alcance.md`. Dentro de Docker, cada servicio escucha en 8080.
- **Scripts**: los archivos `.sh` DEBEN conservar fin de línea LF.

El stack y estas convenciones NO DEBEN cambiar sin el acuerdo del equipo.

## Flujo de desarrollo y calidad

1. Todo cambio de alcance DEBE pasar por Spec Kit: especificación, plan y tareas antes del código.
2. Las dudas de la especificación DEBEN resolverse antes de planificar.
3. El plan DEBE incluir la revisión de esta constitución. Toda excepción DEBE quedar justificada
   en su sección "Complexity Tracking".
4. El equipo DEBE revisar cada documento antes de pasar al siguiente paso.
5. Todo cambio de esquema DEBE hacerse con una migración Flyway nueva. Una migración ya aplicada
   en la computadora de otro integrante NO DEBE editarse.

## Governance

- Esta constitución tiene prioridad sobre las demás prácticas del proyecto. Si contradice a
  `docs/alcance.md` o a `CLAUDE.md`, el equipo DEBE corregir el documento equivocado.
- **Enmiendas**: cualquier integrante puede proponer una. Se adopta con el acuerdo del equipo,
  explicando el motivo y actualizando la versión y la fecha.
- **Versionado**: MAJOR al quitar o redefinir un principio, MINOR al agregar o ampliar uno, y
  PATCH para aclaraciones de redacción.
- **Cumplimiento**: se revisa al aprobar cada plan y al cerrar cada parte.
- `CLAUDE.md` es la guía de trabajo diario para el asistente de código.

**Version**: 1.2.0 | **Ratified**: 2026-12-15 | **Last Amended**: 2026-12-16
