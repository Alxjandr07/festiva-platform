# Demo de evaluación: estado de cuenta del cliente

Apartado de Festiva que se construye para la evaluación de Construcción de Software.
Tema asignado por el docente: **consulta (select) a las tablas de clientes y facturas/saldo**,
funcionando con microservicios y caché en Redis.

## 1. Qué hace el apartado

Un cliente de Festiva (la familia que organiza un evento) recibe facturas por los servicios
que contrata y las va pagando por partes. El apartado permite:

| # | Consulta | Ejemplo de uso |
|---|----------|----------------|
| 1 | Listar clientes (con filtro por ciudad) | El equipo de Festiva busca los clientes de Guayaquil |
| 2 | Ver un cliente | Datos de contacto y ciudad |
| 3 | Ver las facturas de un cliente | Número SRI, concepto, total, pagado, saldo y estado de cada factura |
| 4 | Ver el saldo del cliente | Total facturado, total pagado y saldo pendiente |
| 5 | Ver el estado de cuenta | Cliente + facturas + saldo en una sola respuesta (une los dos microservicios) |
| 6 | Registrar un pago | Sirve para demostrar que la caché se invalida y el saldo se actualiza |

## 2. Arquitectura

```
Navegador / Postman
        │
        ▼
api-gateway :8080  ──(Redis: límite de peticiones)
        │
        ├──► identity-service :8081 ──► identity_db (tabla cliente)
        │           └── Redis: cache:cliente:{id}
        │
        └──► payment-service  :8085 ──► payment_db (tablas factura y pago)
                    ├── Redis: cache:facturas:{clienteId}, cache:saldo:{clienteId}
                    └── llama a identity-service por la red interna para armar el estado de cuenta
```

- Dos microservicios de Festiva con nombres del documento integral: **identity-service** (clientes) y
  **payment-service** (facturas, pagos y saldo).
- Cada uno con **su propia base** en el mismo PostgreSQL: `identity_db` y `payment_db`.
  Ningún servicio lee la base del otro; `payment-service` pide los datos del cliente por HTTP.
- **Redis** como caché (con TTL), para la clave de idempotencia de pagos y para el límite de peticiones del gateway.
- **API Gateway** como única puerta de entrada.

## 3. Tecnologías (las del documento integral)

| Pieza | Tecnología |
|-------|-----------|
| Microservicios | Java 21 + Spring Boot 3 |
| Base de datos | PostgreSQL 16 + Flyway (migraciones) |
| Caché | Redis 7 |
| Entrada | Spring Cloud Gateway |
| Ejecución | Docker + Docker Compose |
| Pantalla de demostración | HTML + JavaScript simple (servida por el gateway) |

## 4. Modelo de datos

### identity_db.cliente
| Campo | Tipo | Regla |
|-------|------|-------|
| id | UUID | PK |
| nombres, apellidos | VARCHAR(80) | obligatorios |
| correo | VARCHAR(120) | obligatorio, único |
| telefono | VARCHAR(20) | opcional |
| ciudad | VARCHAR(60) | obligatoria |
| estado | VARCHAR(10) | ACTIVO · INACTIVO |
| creado_en, actualizado_en | TIMESTAMPTZ | auditoría |

### payment_db.factura
| Campo | Tipo | Regla |
|-------|------|-------|
| id | UUID | PK |
| cliente_id | UUID | REF a identity-service (sin clave foránea: otra base) |
| numero | VARCHAR(17) | formato SRI `001-001-000000123`, único |
| concepto | VARCHAR(150) | p. ej. "Paquete boda: catering y DJ" |
| total_centavos | BIGINT | > 0 (dinero en centavos) |
| moneda | CHAR(3) | USD |
| estado | VARCHAR(15) | EMITIDA · PAGADA_PARCIAL · PAGADA · ANULADA |
| emitida_en, vence_en | DATE | vence_en ≥ emitida_en |

### payment_db.pago
| Campo | Tipo | Regla |
|-------|------|-------|
| id | UUID | PK |
| factura_id | UUID | FK a factura (misma base) |
| monto_centavos | BIGINT | > 0 y nunca mayor que el saldo de la factura |
| metodo | VARCHAR(15) | TARJETA · TRANSFERENCIA · ALCANCIA |
| clave_idempotencia | VARCHAR(64) | única: un doble clic no paga dos veces |
| pagado_en | TIMESTAMPTZ | |

**Saldo de una factura** = total − suma de sus pagos.
**Saldo del cliente** = suma de los saldos de sus facturas no anuladas.

## 5. Endpoints

| Método y ruta (a través del gateway) | Servicio | Caché Redis (TTL) |
|---|---|---|
| `GET /api/v1/clientes?ciudad=Guayaquil` | identity | `cache:clientes:{ciudad}` (2 min) |
| `GET /api/v1/clientes/{id}` | identity | `cache:cliente:{id}` (10 min) |
| `GET /api/v1/clientes/{id}/facturas` | payment | `cache:facturas:{clienteId}` (5 min) |
| `GET /api/v1/clientes/{id}/saldo` | payment | `cache:saldo:{clienteId}` (1 min) |
| `GET /api/v1/clientes/{id}/estado-cuenta` | payment (+ identity) | usa las cachés anteriores |
| `POST /api/v1/pagos` (cabecera `Idempotency-Key`) | payment | borra facturas y saldo del cliente; `idem:{clave}` (24 h) |

Cada respuesta con caché trae la cabecera **`X-Cache: HIT`** o **`X-Cache: MISS`** y el tiempo
de respuesta, para mostrar en la evaluación la diferencia entre leer de Redis y leer de PostgreSQL.

## 6. Puertos

| Servicio | Dentro de Docker | Desde tu PC |
|---|---|---|
| postgres | `postgres:5432` | `localhost:5433` |
| redis | `redis:6379` | `localhost:6379` |
| api-gateway | `api-gateway:8080` | `localhost:8080` |
| identity-service | `identity-service:8080` | `localhost:8081` |
| payment-service | `payment-service:8080` | `localhost:8085` |

## 7. Plan por partes

| Parte | Entregable | Cómo se comprueba |
|---|---|---|
| 1 | Infraestructura: PostgreSQL con dos bases, Redis | `docker compose ps` en *healthy* y las dos bases creadas |
| 2 | identity-service: clientes con caché | `GET /clientes` muestra MISS y luego HIT |
| 3 | payment-service: facturas y saldo con caché | saldo correcto por cliente |
| 4 | Estado de cuenta (une los dos servicios) y registro de pagos | un pago cambia el saldo y limpia la caché |
| 5 | api-gateway con límite de peticiones en Redis | todo responde por `localhost:8080` |
| 6 | Pantalla de demostración y guion para la evaluación | flujo completo en el navegador |
