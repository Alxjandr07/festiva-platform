# Feature Specification: Festiva en tres máquinas virtuales

**Feature Branch**: `002-maquinas-virtuales`

**Created**: 2026-12-16

**Status**: Approved

**Input**: "Implementemos, pero solo si se pueden tener ambas cosas: que el sistema funcione con Docker y
también con las máquinas virtuales."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - La versión con Docker sigue igual (Priority: P1)

El grupo enciende la demo en una sola computadora con el mismo comando de siempre.

**Why this priority**: es la versión probada y el respaldo para la exposición.

**Independent Test**: ejecutar `demo/probar-fallas.ps1` sin diferencias.

**Acceptance Scenarios**:

1. **Given** un `.env` sin cambios, **When** se ejecuta `docker compose up -d --wait`, **Then** arrancan las cinco piezas en esa computadora.

### User Story 2 - Cada papel en su máquina (Priority: P2)

El grupo enciende tres máquinas (datos, caché y servicios) y abre la misma pantalla desde Windows.

**Why this priority**: muestra la separación física de la arquitectura.

**Independent Test**: con las tres máquinas encendidas, consultar un cliente dos veces y registrar un pago.

**Acceptance Scenarios**:

1. **Given** las tres máquinas encendidas, **When** se consulta dos veces, **Then** se ve `MISS` y luego `HIT`.
2. **Given** las tres máquinas encendidas, **When** se registra un pago, **Then** el saldo baja y la repetición no cobra otra vez.

### User Story 3 - Desconectar una máquina (Priority: P2)

El grupo corta la red de una máquina y muestra qué falla y qué sigue.

**Why this priority**: es la evidencia que pide el docente.

**Independent Test**: cortar la red de cada máquina y comparar con la tabla de fallas de `001-estado-cuenta`.

**Acceptance Scenarios**:

1. **Given** la máquina de caché sin red, **When** se consulta, **Then** responde con `MISS`, y un pago se rechaza nombrando a `redis`.
2. **Given** la máquina de datos sin red, **When** se consulta algo que no está en caché, **Then** hay un error que nombra a `postgres`.
3. **Given** el microservicio de clientes sin comunicación, **When** se pide el estado de cuenta, **Then** el error lo dice, y facturas y saldo siguen.
4. **Given** una máquina que recupera la red, **When** pasa menos de un minuto, **Then** todo vuelve a funcionar sin cambios a mano.

### Edge Cases

- Al cortar la red de una máquina las conexiones quedan abiertas sin respuesta, a diferencia de un contenedor apagado. Aun así, ningún error tarda 5 segundos o más.
- Si una máquina tiene otra IP, solo se cambia `.env`.
- Los pagos de una versión no aparecen en la otra: cada una tiene sus datos.

## Requirements *(mandatory)*

- **FR-001**: El sistema DEBE funcionar en una computadora con Docker y en tres máquinas, con el mismo código e imágenes.
- **FR-002**: La elección entre ambas versiones DEBE hacerse solo en `infra/.env`.
- **FR-003**: Las piezas DEBEN definirse una sola vez; los archivos de cada máquina solo agregan lo que cambia.
- **FR-004**: El comportamiento ante fallas DEBE ser el de la especificación `001-estado-cuenta`.
- **FR-005**: Las contraseñas DEBEN llegar por `infra/.env` también en las máquinas virtuales.

## Success Criteria *(mandatory)*

- **SC-001**: `demo/probar-fallas.ps1` sigue sin diferencias en la versión con Docker.
- **SC-002**: Con una máquina sin red, toda respuesta llega en menos de 5 segundos.
- **SC-003**: El sistema se recupera en menos de 60 segundos al volver la red.

## Assumptions

- Los dos microservicios y el gateway comparten la máquina de servicios, como en el esquema de referencia del curso.
- Se usa VirtualBox, que ya está instalado. Los archivos sirven igual en VMware o Hyper-V.
- Las máquinas están en una red interna de la computadora, no en Internet.
