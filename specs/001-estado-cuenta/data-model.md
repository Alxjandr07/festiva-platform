# Data Model: Estado de cuenta del cliente

## identity_db.cliente

| Campo | Tipo | Reglas |
|---|---|---|
| id | UUID | PK |
| nombres, apellidos | VARCHAR(80) | NOT NULL |
| correo | VARCHAR(120) | NOT NULL, UNIQUE |
| telefono | VARCHAR(20) | opcional |
| ciudad | VARCHAR(60) | NOT NULL, índice por `lower(ciudad)` |
| estado | VARCHAR(10) | CHECK: ACTIVO, INACTIVO |
| creado_en, actualizado_en | TIMESTAMPTZ | NOT NULL, por defecto `now()` |

## payment_db.factura

| Campo | Tipo | Reglas |
|---|---|---|
| id | UUID | PK |
| cliente_id | UUID | NOT NULL, índice; referencia sin clave foránea |
| numero | VARCHAR(17) | NOT NULL, UNIQUE, CHECK de formato `001-001-000000123` |
| concepto | VARCHAR(150) | NOT NULL |
| total_centavos | BIGINT | NOT NULL, CHECK > 0 |
| moneda | CHAR(3) | NOT NULL, CHECK = USD |
| estado | VARCHAR(15) | CHECK: EMITIDA, PAGADA_PARCIAL, PAGADA, ANULADA |
| emitida_en, vence_en | DATE | NOT NULL, CHECK `vence_en >= emitida_en` |

## payment_db.pago

| Campo | Tipo | Reglas |
|---|---|---|
| id | UUID | PK |
| factura_id | UUID | NOT NULL, FK a `factura`, índice |
| monto_centavos | BIGINT | NOT NULL, CHECK > 0 |
| metodo | VARCHAR(15) | CHECK: TARJETA, TRANSFERENCIA, ALCANCIA |
| clave_idempotencia | VARCHAR(64) | NOT NULL, UNIQUE |
| pagado_en | TIMESTAMPTZ | NOT NULL |

## Cálculos

- Saldo de una factura = `total_centavos` − suma de sus pagos.
- Saldo del cliente = suma de los saldos de sus facturas que no estén ANULADAS.
- Que un pago no supere el saldo se valida con la factura bloqueada, porque un CHECK no ve otras filas.

## Estados de la factura

```text
EMITIDA ──pago parcial──► PAGADA_PARCIAL ──completa──► PAGADA
   └──────────────── pago total ─────────────────────────►┘
ANULADA: solo viene de los datos de prueba y no admite pagos
```

## Claves de Redis

| Clave | Servicio | TTL | Contenido |
|---|---|---|---|
| `cache:clientes:{ciudad}` | identity | 2 min | Lista; ciudad sin espacios laterales y en minúsculas; `_TODAS` sin filtro, en mayúsculas para no coincidir con una ciudad |
| `cache:cliente:{id}` | identity | 10 min | Cliente |
| `cache:facturas:{clienteId}` | payment | 5 min | Facturas con pagado y saldo |
| `cache:saldo:{clienteId}` | payment | 1 min | Totales |
| `idem:{clave}` | payment | 24 h | Pago registrado |

El gateway crea además sus propias claves para el límite de peticiones. Los errores no se guardan.

## Datos de prueba

- Unos 10 clientes de Quevedo, Guayaquil y Quito, con UUID fijos y al menos uno INACTIVO.
- Facturas con esos mismos UUID en los cuatro estados, cuyos pagos suman lo que indica su estado.
- El caso de la historia 2: $1.000,00 con $400,00 pagados y una anulada de $300,00.
- Un cliente sin facturas.
