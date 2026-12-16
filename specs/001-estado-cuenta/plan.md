# Implementation Plan: Estado de cuenta del cliente

**Branch**: `001-estado-cuenta` | **Date**: 2026-12-15 | **Spec**: [spec.md](./spec.md)

## Summary

Dos microservicios independientes, identity-service (clientes) y payment-service (facturas, pagos y
saldo), detrás de un API Gateway. Cada uno tiene su base en PostgreSQL y usa Redis como caché.
payment-service arma el estado de cuenta preguntando a identity-service por HTTP. El diseño permite
apagar cada contenedor y observar qué función se detiene y cuál continúa.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 3.5.16 (Web, Data JPA, Data Redis, Validation, Actuator),
Flyway, y Spring Cloud 2025.0.3 (Gateway) solo en el gateway

**Storage**: PostgreSQL 16 (`identity_db`, `payment_db`) y Redis 7

**Testing**: JUnit 5 y Mockito; Testcontainers para las reglas que dependen de PostgreSQL y Redis;
script de PowerShell para las fallas

**Target Platform**: contenedores Linux en Docker Desktop, sobre Windows 11

**Project Type**: microservicios web con una pantalla estática

**Performance Goals**: mediana de una consulta en caché menor que la mediana sin caché (SC-002)

**Constraints**: respuesta o error claro en menos de 5 s con una pieza apagada; recuperación en menos
de 60 s

**Scale/Scope**: demostración local, unos 10 clientes y 20 facturas, 3 aplicaciones y 1 pantalla

## Constitution Check

*GATE: revisado antes de la investigación y otra vez después del diseño.*

| Principio | Cómo lo cumple el plan | Resultado |
|---|---|---|
| I. Dueño de sus datos | Una base y un usuario por servicio; cliente por HTTP con timeout | Cumple |
| II. Dinero exacto | `BIGINT` y `long`; bloqueo de la factura; clave única en la base | Cumple |
| III. Caché coherente | Claves y TTL del alcance; `X-Cache`; borrado antes y después de confirmar el pago | Cumple |
| IV. Secretos | Variables desde `infra/.env` | Cumple |
| V. Partes comprobadas | Una fase por parte, con su prueba en [quickstart.md](./quickstart.md) | Cumple |
| VI. Alcance pequeño | Sin código compartido, colas, circuit breaker ni registro de servicios | Cumple |
| VII. Fallas demostrables | Tiempos cortos, error con `pieza` y script de evidencia | Cumple |

## Project Structure

### Documentation (this feature)

```text
specs/001-estado-cuenta/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/api.yaml
├── checklists/requirements.md
└── tasks.md             # lo crea /speckit-tasks
```

### Source Code (repository root)

```text
infra/
├── docker-compose.yml           # se agregan los tres servicios
└── postgres/init/01-crear-bases.sh
services/
├── identity-service/
│   ├── Dockerfile
│   ├── pom.xml, mvnw, mvnw.cmd
│   └── src/
│       ├── main/java/ec/festiva/identity/{cliente,cache,error}/
│       ├── main/resources/application.yml
│       ├── main/resources/db/migration/   # V1 tabla, V2 datos de prueba
│       └── test/java/ec/festiva/identity/
└── payment-service/
    └── (igual) ec/festiva/payment/{factura,pago,estadocuenta,cache,error}/
gateway/
└── api-gateway/
    └── src/main/
        ├── java/ec/festiva/gateway/
        └── resources/{application.yml,static/index.html}
demo/
├── guion.md                     # pasos para exponer
├── probar-fallas.ps1            # apaga, consulta, enciende y guarda la evidencia
└── evidencias/
```

**Structure Decision**: tres aplicaciones Maven separadas, sin módulo común. Se repite un poco de
código (caché y errores), a cambio de que cada servicio se compile y ejecute por su cuenta.

## Cómo viaja una solicitud

**Consulta con caché**: el servicio busca la clave en Redis. Si está, responde `HIT`. Si no está, o
Redis no responde, lee PostgreSQL, intenta guardar la copia y responde `MISS`.

**Pago**:

1. Buscar `idem:{clave}` en Redis. Si Redis no responde, rechazar con 503.
2. Abrir una transacción y bloquear la fila de la factura.
3. Buscar la clave en la tabla `pago`. Si existe, devolver ese pago o rechazarla si los datos cambian.
4. Validar estado y saldo, guardar el pago y actualizar el estado de la factura.
5. Borrar de Redis las facturas y el saldo del cliente. Si falla, deshacer todo y responder 503.
6. Confirmar la transacción, borrar otra vez esas claves y guardar `idem:{clave}`.

## Fases

| Fase | Parte | Contenido | Historias |
|---|---|---|---|
| 1 | 1 | Crear `infra/.env` y comprobar PostgreSQL y Redis | Base |
| 2 | 2 | identity-service | US1 |
| 3 | 3 | payment-service: facturas y saldo | US2 |
| 4 | 4 | Estado de cuenta y pagos | US3, US4 |
| 5 | 5 | Gateway y límite de peticiones | US5, US6 |
| 6 | 6 | Pantalla, script de fallas, guion y evidencia | US5, US6 |

Las fallas de cada servicio se prueban al terminar su fase, no solo al final.

## Riesgos a comprobar

| Riesgo | Comprobación |
|---|---|
| Al apagar un contenedor, su nombre deja de resolverse y la espera puede superar el timeout | Medir cada falla contra los 5 s (SC-006) |
| Una lectura simultánea puede volver a guardar un saldo viejo justo después de un pago | Ventana mínima; el saldo vence en 1 min y las facturas en 5 min |
| Desde Docker Desktop, el gateway puede ver una misma IP para todos | El límite por origen se muestra desde una sola PC |
| Spring Boot 3.5 ya no recibe parches gratuitos | Ver [research.md](./research.md), decisión 1 |

## Complexity Tracking

Sin excepciones a la constitución.
