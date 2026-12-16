---
description: "Tareas para construir el estado de cuenta del cliente"
---

# Tasks: Estado de cuenta del cliente

**Input**: Design documents from `/specs/001-estado-cuenta/`

**Prerequisites**: [plan.md](./plan.md), [spec.md](./spec.md), [research.md](./research.md),
[data-model.md](./data-model.md), [contracts/api.yaml](./contracts/api.yaml)

**Tests**: recomendadas, no exigidas por el docente. Se incluyen solo para dinero, idempotencia,
caché y fallas entre servicios.

**Organization**: una fase por historia, en el orden del plan. No se empieza una fase sin cumplir el
**Checkpoint** de la anterior.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: se puede hacer en paralelo (otro archivo y sin depender de tareas pendientes)
- **[USn]**: historia de la especificación

## Path Conventions

- `ID/` = `services/identity-service/src/main/java/ec/festiva/identity/`
- `PAY/` = `services/payment-service/src/main/java/ec/festiva/payment/`
- `GW/` = `gateway/api-gateway/src/main/java/ec/festiva/gateway/`
- Pruebas: la misma ruta, cambiando `main` por `test`

---

## Phase 1: Setup (Parte 1)

**Purpose**: tener PostgreSQL y Redis funcionando en la PC

- [x] T001 Crear `infra/.env` desde `infra/.env.example` con contraseñas propias y comprobar con `git check-ignore` que Git lo ignora
- [x] T002 Agregar `REDIS_PASSWORD` al entorno de `redis` y `restart: unless-stopped` a ambos servicios en `infra/docker-compose.yml`
- [x] T003 [P] Agregar `mvnw text eol=lf` en `.gitattributes`
- [x] T004 Levantar `infra/docker-compose.yml` y comprobar, con los comandos de `README.md`, las dos bases, el acceso denegado entre usuarios y el `PONG` de Redis

**Checkpoint**: `postgres` y `redis` en *healthy*, y cada usuario entra solo a su base.

---

## Phase 2: Foundational

**Purpose**: los dos proyectos arrancan vacíos dentro de Docker

**⚠️ CRITICAL**: ninguna historia empieza antes de terminar esta fase

- [ ] T005 [P] Crear el proyecto Maven con `pom.xml` (Spring Boot 3.5.16), `mvnw`, `mvnw.cmd` y `IdentityApplication.java` en `services/identity-service/`
- [ ] T006 [P] Crear el proyecto Maven con `pom.xml` (Spring Boot 3.5.16), `mvnw`, `mvnw.cmd` y `PaymentApplication.java` en `services/payment-service/`
- [ ] T007 [P] Configurar base, Redis, UTC y tiempos de espera de research.md (decisiones 3 y 4) en `services/identity-service/src/main/resources/application.yml`
- [ ] T008 [P] Configurar lo mismo para `payment_db` en `services/payment-service/src/main/resources/application.yml`
- [ ] T009 [P] Crear `services/identity-service/Dockerfile` y `.dockerignore` en dos etapas
- [ ] T010 [P] Crear `services/payment-service/Dockerfile` y `.dockerignore` en dos etapas
- [ ] T011 Agregar ambos servicios con puertos 8081 y 8085, variables, salud `liveness` y `restart: unless-stopped` en `infra/docker-compose.yml` (depende de T005 a T010)

**Checkpoint**: los cuatro contenedores en *healthy*.

---

## Phase 3: User Story 1 - Consultar clientes (Priority: P1) 🎯 MVP (Parte 2)

**Goal**: listar, filtrar y ver clientes, mostrando si vinieron de Redis o de PostgreSQL

**Independent Test**: en `localhost:8081`, listar Guayaquil dos veces da `MISS` y luego `HIT`

### Implementation for User Story 1

- [ ] T012 [US1] Crear la tabla en `services/identity-service/src/main/resources/db/migration/V1__crear_cliente.sql` con las reglas de data-model.md: `cliente.id`, `cliente.nombres`, `cliente.apellidos`, `cliente.correo`, `cliente.telefono`, `cliente.ciudad`, `cliente.estado`, `cliente.creado_en`, `cliente.actualizado_en`
- [ ] T013 [US1] Insertar unos 10 clientes con UUID fijos en `services/identity-service/src/main/resources/db/migration/V2__datos_prueba.sql`
- [ ] T014 [P] [US1] Crear `Cliente.java`, `EstadoCliente.java`, `ClienteRepository.java` y `ClienteRespuesta.java` en `ID/cliente/`
- [ ] T015 [P] [US1] Crear `CacheRedis.java` en `ID/cache/`: leer y guardar JSON con TTL, y tratar Redis caído como `MISS`
- [ ] T016 [P] [US1] Crear `ErrorRespuesta.java` y `ManejadorErrores.java` en `ID/error/` con 400, 404 y 503 que nombra la `pieza`
- [ ] T017 [US1] Implementar `ClienteService.java` en `ID/cliente/`, normalizando la ciudad y usando las claves de data-model.md (depende de T014 y T015)
- [ ] T018 [US1] Implementar los dos GET en `ID/cliente/ClienteController.java` con `X-Cache` y `X-Tiempo-Ms`, según contracts/api.yaml (depende de T016 y T017)

### Tests for User Story 1

- [ ] T019 [US1] Probar `MISS`, `HIT`, ciudad con espacios y mayúsculas, y 404 en `ClienteApiIT.java` con Testcontainers; confirmar que funciona con Docker 29
- [ ] T020 [US1] Apagar Redis y PostgreSQL por separado, medir que cada respuesta tarde menos de 5 s y documentar los comandos en `README.md`

**Checkpoint**: la Parte 2 funciona sola, incluidas sus dos fallas.

---

## Phase 4: User Story 2 - Consultar facturas y saldo (Priority: P1) (Parte 3)

**Goal**: ver las facturas y el saldo exacto de un cliente

**Independent Test**: en `localhost:8085`, el cliente del caso $1.000/$400 debe $600, sin contar la anulada

### Implementation for User Story 2

- [ ] T021 [US2] Crear `services/payment-service/src/main/resources/db/migration/V1__crear_factura_y_pago.sql` con las reglas de data-model.md: `factura.id`, `factura.cliente_id`, `factura.numero`, `factura.concepto`, `factura.total_centavos`, `factura.moneda`, `factura.estado`, `factura.emitida_en`, `factura.vence_en`, `pago.id`, `pago.factura_id`, `pago.monto_centavos`, `pago.metodo`, `pago.clave_idempotencia`, `pago.pagado_en`
- [ ] T022 [US2] Insertar facturas y pagos para los UUID de T013, con los casos de data-model.md, en `services/payment-service/src/main/resources/db/migration/V2__datos_prueba.sql`
- [ ] T023 [P] [US2] Crear `Factura.java`, `EstadoFactura.java`, `FacturaRepository.java`, `FacturaRespuesta.java` y `SaldoRespuesta.java` en `PAY/factura/`
- [ ] T024 [P] [US2] Crear `Pago.java`, `MetodoPago.java` y `PagoRepository.java` en `PAY/pago/`
- [ ] T025 [P] [US2] Crear `CacheRedis.java` en `PAY/cache/`, con lectura tolerante a fallos
- [ ] T026 [P] [US2] Crear `ErrorRespuesta.java` y `ManejadorErrores.java` en `PAY/error/`
- [ ] T027 [US2] Implementar `FacturaService.java` en `PAY/factura/` con el cálculo de saldos en `long` (depende de T023 a T025)
- [ ] T028 [US2] Implementar facturas y saldo en `PAY/factura/FacturaController.java` con `X-Cache` y `X-Tiempo-Ms` (depende de T026 y T027)

### Tests for User Story 2

- [ ] T029 [P] [US2] Probar saldos con facturas parciales, pagadas, anuladas y sin facturas en `FacturaServiceTest.java`
- [ ] T030 [US2] Comparar el saldo de todos los clientes con un cálculo SQL, probar con Redis y PostgreSQL apagados, y documentar los comandos en `README.md`

**Checkpoint**: clientes y facturas funcionan cada uno por su cuenta.

---

## Phase 5: User Story 3 - Estado de cuenta completo (Priority: P2) (Parte 4)

**Goal**: unir los datos de los dos servicios en una respuesta

**Independent Test**: coincide con las consultas separadas; con identity-service apagado da 503

### Implementation for User Story 3

- [ ] T031 [US3] Crear `ClienteHttp.java` en `PAY/estadocuenta/` con `RestClient`, 1 s para conectar y 3 s para leer, conservando el 404 y la `pieza` del 503
- [ ] T032 [US3] Implementar `EstadoCuentaService.java` y `EstadoCuentaRespuesta.java` en `PAY/estadocuenta/`, pidiendo primero el cliente (depende de T031)
- [ ] T033 [US3] Implementar el GET en `PAY/estadocuenta/EstadoCuentaController.java`, con `HIT` solo si las tres partes lo son (depende de T032)

### Tests for User Story 3

- [ ] T034 [US3] Probar respuesta correcta, 404, 503 y espera agotada en `ClienteHttpTest.java` con un servidor simulado
- [ ] T035 [US3] Apagar `identity-service` y comprobar que el estado de cuenta falla en menos de 5 s mientras facturas y saldo siguen; documentarlo en `README.md`

**Checkpoint**: se ve a un servicio depender del otro.

---

## Phase 6: User Story 4 - Registrar un pago (Priority: P2) (Parte 4)

**Goal**: pagar sin duplicar, sin pasarse del saldo y sin dejar datos viejos en caché

**Independent Test**: consultar saldo, pagar y volver a consultar: `MISS` con el saldo nuevo

### Tests for User Story 4

> Estas pruebas cubren el dinero: escribirlas primero y ver que fallan.

- [ ] T036 [P] [US4] Probar pago parcial, total, excedido, anulada y ya pagada en `PagoServiceTest.java`
- [ ] T037 [P] [US4] Probar la misma clave 10 veces, clave con otros datos, dos pagos simultáneos y borrado de caché en `PagoApiIT.java` con Testcontainers

### Implementation for User Story 4

- [ ] T038 [P] [US4] Agregar a `PAY/cache/CacheRedis.java` las operaciones estrictas, que fallan si Redis no responde: leer `idem:{clave}` y borrar las claves del cliente
- [ ] T039 [P] [US4] Agregar la búsqueda con bloqueo `PESSIMISTIC_WRITE` en `PAY/factura/FacturaRepository.java`
- [ ] T040 [P] [US4] Crear `SolicitudPago.java` y `PagoRespuesta.java` en `PAY/pago/` con las validaciones de data-model.md: `pago.monto_centavos`, `pago.metodo`
- [ ] T041 [US4] Implementar los seis pasos del pago de plan.md en `PAY/pago/PagoService.java` (depende de T038 a T040)
- [ ] T042 [US4] Implementar el POST en `PAY/pago/PagoController.java` con `Idempotency-Key` obligatoria y los códigos 200, 201, 404, 409 y 422; validar la clave con data-model.md: `pago.clave_idempotencia` (depende de T041)
- [ ] T043 [US4] Ejecutar T036 y T037, comprobar que sin Redis el pago se rechaza y nada cambia, y documentarlo en `README.md`

**Checkpoint**: la Parte 4 está completa.

---

## Phase 7: User Story 5 - Comprobar las fallas (Priority: P2) (Partes 5 y 6)

**Goal**: entrada única y evidencia de lo que se detiene al apagar cada pieza

**Independent Test**: el script recorre las cinco fallas y todas coinciden con la especificación

### Implementation for User Story 5

- [ ] T044 [US5] Crear el proyecto Maven con Spring Cloud 2025.0.3, `GatewayApplication.java` y `Dockerfile` en `gateway/api-gateway/`
- [ ] T045 [US5] Configurar rutas, respuesta máxima de 4 s y límite de 10 por segundo con picos de 20 en `gateway/api-gateway/src/main/resources/application.yml`; las rutas de facturas, saldo y estado de cuenta van antes que la de clientes
- [ ] T046 [P] [US5] Crear `LimitePorIp.java` y `ManejadorErrores.java` en `GW/`, con 503 que nombra el servicio caído
- [ ] T047 [US5] Agregar `api-gateway` con puerto 8080 en `infra/docker-compose.yml` (depende de T044 a T046)
- [ ] T048 [US5] Comprobar las rutas de contracts/api.yaml por `localhost:8080`, el 429 y que sin Redis las consultas pasen sin demora; documentarlo en `README.md`
- [ ] T049 [US5] Crear `demo/probar-fallas.ps1`: por cada pieza, preparar caché, apagar, consultar, medir, encender, medir la recuperación y guardar en `demo/evidencias/`; debe encender todo al final aunque algo falle
- [ ] T050 [US5] Ejecutar `demo/probar-fallas.ps1` y corregir lo que no coincida con la tabla de fallas de spec.md

**Checkpoint**: hay evidencia de las cinco fallas, con errores en menos de 5 s y recuperación en menos de 60 s.

---

## Phase 8: User Story 6 - Pantalla de demostración (Priority: P3) (Parte 6)

**Goal**: recorrer todo desde el navegador

**Independent Test**: buscar un cliente, ver su cuenta, pagar y ver el saldo nuevo

### Implementation for User Story 6

- [ ] T051 [US6] Crear `gateway/api-gateway/src/main/resources/static/index.html` con búsqueda, estado de cuenta, pago, origen `HIT` o `MISS` y tiempo; insertar los datos como texto, no como HTML
- [ ] T052 [US6] Mostrar los errores 429 y 503 sin bloquear las demás funciones, y mantener la misma clave al reintentar un pago, en `gateway/api-gateway/src/main/resources/static/index.html`
- [ ] T053 [US6] Recorrer la pantalla en el navegador con todo encendido y con una pieza apagada, y guardar capturas en `demo/evidencias/`

**Checkpoint**: el flujo completo se muestra en menos de 5 minutos.

---

## Phase 9: Polish & Cross-Cutting Concerns

- [ ] T054 [P] Escribir `demo/guion.md`: pasos, resultado esperado, qué explicar y espacio para la evidencia
- [ ] T055 [P] Crear `demo/medir-cache.ps1` para comparar la mediana de 20 consultas con y sin caché, y guardar el resultado en `demo/evidencias/`
- [ ] T056 Actualizar `README.md` con el arranque completo y los problemas encontrados
- [ ] T057 Recorrer `specs/001-estado-cuenta/quickstart.md` desde cero, con volúmenes nuevos, en la PC de otro integrante
- [ ] T058 Comprobar con una búsqueda en el repositorio que no haya contraseñas fuera de `infra/.env`
- [ ] T059 Ensayar `demo/guion.md`: cada integrante explica la tabla de fallas sin leerla

---

## Dependencies & Execution Order

```text
Phase 1 ─► Phase 2 ─► US1 ─► US2 ─► US3 ─► US4 ─► US5 ─► US6 ─► Polish
```

- Por la constitución (principio V) las partes van en orden, aunque US1 y US2 no dependan en código.
- US3 necesita US1 y US2. US4 necesita solo US2.
- US5 necesita US1 a US4, porque prueba las fallas de todo.
- US6 necesita el gateway de US5.

### Parallel Opportunities

- Fase 2: T005 y T006 primero; después T007 a T010.
- US1: T014, T015 y T016.
- US2: T023, T024, T025 y T026.
- US4: T036 y T037; luego T038, T039 y T040.
- Cierre: T054 y T055.

## Parallel Example: User Story 1

```text
Integrante A: T014 en ID/cliente/
Integrante B: T015 en ID/cache/
Integrante C: T016 en ID/error/
```

## Implementation Strategy

1. **MVP**: fases 1 a 3. Ya muestra un microservicio con caché y sus fallas.
2. **Tema asignado completo**: agregar US2 (clientes, facturas y saldo).
3. **Microservicios colaborando**: agregar US3 y US4.
4. **Evaluación completa**: agregar US5, US6 y el cierre.

## Notes

- Marcar cada tarea con `[x]` solo después de comprobarla.
- Hacer un commit al cumplir cada Checkpoint.
- Si algo cambia la especificación, actualizar primero `spec.md`.
