# Feature Specification: Interfaz nueva y apartado Actividad

**Feature Branch**: `003-interfaz-actividad` | **Created**: 2026-12-16 | **Status**: Approved

**Input**: "Hay que mejorar esa interfaz, está muy fea y simple. Eso que tiene como auditoría al final está
chévere, pero me gustaría un botón que muestre todo eso y más claro, con más datos que describan la acción, en
otro apartado que cargue."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Consultar y pagar con una pantalla más clara (Priority: P1)

El estudiante busca un cliente, ve cuánto debe y paga una factura desde su propia fila.

**Independent Test**: buscar un cliente, abrirlo y pagar una factura.

1. **Given** la lista de clientes, **When** se escribe parte de un nombre, **Then** solo quedan los que coinciden.
2. **Given** una factura con saldo, **When** se pulsa Pagar en su fila, **Then** se abre el pago con esa factura.
3. **Given** una pieza desconectada, **When** se usa una función que la necesita, **Then** se nombra la pieza y lo demás sigue disponible.

### User Story 2 - Entender qué pasó en cada acción (Priority: P1)

El estudiante abre Actividad, elige una acción y explica su recorrido paso a paso.

**Independent Test**: hacer una consulta `MISS`, una `HIT`, un pago y una falla, y leer el detalle de cada una.

1. **Given** una acción registrada, **When** se abre, **Then** se ven su explicación, los pasos por cada pieza, los tiempos, lo enviado y lo recibido.
2. **Given** varias acciones, **When** se filtra, **Then** se ven solo las de Redis, PostgreSQL, pagos o errores.
3. **Given** acciones registradas, **When** se recarga la página, **Then** siguen ahí.
4. **Given** acciones registradas, **When** se pulsa Descargar, **Then** se obtiene un archivo para Excel.

## Requirements *(mandatory)*

- **FR-001**: Cada solicitud DEBE quedar en Actividad, también las que fallan.
- **FR-002**: El recorrido DEBE basarse en la respuesta (código, `X-Cache`, `origenes` y `pieza`) y DEBE decirlo. No DEBE afirmar lo que no se puede saber: un `MISS` también ocurre sin Redis.
- **FR-003**: El estado de las piezas DEBE ser el último observado, con su hora.
- **FR-004**: Los datos DEBEN insertarse como texto, nunca como HTML.
- **FR-005**: La pantalla DEBE funcionar sin Internet y en un teléfono.
- **FR-006**: Se conservan los botones que usa `demo/guion.md`.

## Assumptions

- El registro vive en el navegador de cada persona (últimas 200 acciones). No es una auditoría del servidor.
- No cambian los servicios ni sus contratos.
