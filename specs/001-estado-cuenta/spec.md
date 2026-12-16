# Feature Specification: Estado de cuenta del cliente

**Feature Branch**: `001-estado-cuenta`

**Created**: 2026-12-15

**Status**: Draft

**Input**: User description: "Consulta de clientes, facturas y saldo de Festiva, con registro de pagos (docs/alcance.md). Debe servir para entender cómo funcionan los microservicios y dejar evidencia de qué deja de funcionar cuando se desconecta una pieza."

## Términos usados

| Término | Significado |
|---|---|
| Servicio de clientes | Parte independiente que guarda y consulta los clientes |
| Servicio de facturación | Parte independiente que guarda facturas y pagos, y calcula el saldo |
| Almacén principal | Donde se guardan los datos de forma permanente |
| Copia rápida | Copia temporal de una consulta, para responder sin ir al almacén principal |
| Entrada única | Punto por el que pasan todas las solicitudes hacia los servicios |

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Consultar clientes (Priority: P1)

El equipo de Festiva lista los clientes, los filtra por ciudad y abre los datos de uno.

**Why this priority**: es la mitad del tema asignado y todo lo demás parte de un cliente.

**Independent Test**: solo con el servicio de clientes encendido, se lista Guayaquil y se abre un cliente dos veces seguidas.

**Acceptance Scenarios**:

1. **Given** clientes registrados en varias ciudades, **When** se listan sin filtro, **Then** aparecen todos.
2. **Given** clientes en Guayaquil y Quito, **When** se filtra por Guayaquil, **Then** aparecen solo los de Guayaquil.
3. **Given** una consulta sin copia rápida, **When** se hace dos veces seguidas, **Then** la primera indica que vino del almacén principal, la segunda que vino de la copia rápida, y ambas traen los mismos datos.
4. **Given** un identificador que no existe, **When** se consulta, **Then** se informa que el cliente no existe.

---

### User Story 2 - Consultar facturas y saldo (Priority: P1)

El equipo ve las facturas de un cliente y cuánto debe en total.

**Why this priority**: es la otra mitad del tema asignado.

**Independent Test**: solo con el servicio de facturación encendido, se consulta un cliente de prueba y se compara el saldo con la suma hecha a mano.

**Acceptance Scenarios**:

1. **Given** un cliente con facturas, **When** se consultan, **Then** cada una muestra número, concepto, fechas, total, pagado, saldo y estado.
2. **Given** un cliente con una factura de $1.000,00 con $400,00 pagados y otra anulada de $300,00, **When** se consulta su saldo, **Then** se muestra facturado $1.000,00, pagado $400,00 y pendiente $600,00.
3. **Given** un cliente sin facturas, **When** se consulta, **Then** la lista está vacía y el saldo es $0,00.
4. **Given** una consulta sin copia rápida, **When** se repite enseguida, **Then** la segunda indica que vino de la copia rápida.

---

### User Story 3 - Ver el estado de cuenta completo (Priority: P2)

El equipo obtiene en una sola consulta los datos del cliente, sus facturas y su saldo.

**Why this priority**: muestra a dos servicios independientes colaborando sin compartir datos directamente.

**Independent Test**: con los dos servicios encendidos se pide el estado de cuenta y se compara con las consultas separadas.

**Acceptance Scenarios**:

1. **Given** ambos servicios encendidos, **When** se pide el estado de cuenta, **Then** llegan cliente, facturas y saldo, iguales a los de las consultas separadas.
2. **Given** un cliente que no existe, **When** se pide su estado de cuenta, **Then** se informa que no existe.

---

### User Story 4 - Registrar un pago (Priority: P2)

El equipo registra un pago parcial o total y el saldo se actualiza al instante.

**Why this priority**: demuestra que la copia rápida no deja ver un saldo viejo.

**Independent Test**: se consulta el saldo, se registra un pago y se vuelve a consultar.

**Acceptance Scenarios**:

1. **Given** una factura con saldo de $600,00, **When** se pagan $200,00, **Then** el saldo es $400,00 y la factura queda pagada parcialmente.
2. **Given** una factura con saldo de $400,00, **When** se pagan $400,00, **Then** el saldo es $0,00 y la factura queda pagada.
3. **Given** un saldo que está en la copia rápida, **When** se registra un pago, **Then** la siguiente consulta viene del almacén principal con el saldo nuevo.
4. **Given** un pago ya registrado, **When** se repite la misma solicitud con la misma clave, **Then** se devuelve el resultado original y no se cobra otra vez.
5. **Given** una factura con saldo de $400,00, **When** se intentan pagar $500,00, **Then** el pago se rechaza y nada cambia.

---

### User Story 5 - Comprobar qué pasa al desconectar una pieza (Priority: P2)

El estudiante apaga una pieza, observa qué deja de funcionar y qué sigue, la enciende y comprueba que el sistema se recupera.

**Why this priority**: es el propósito de la evaluación: entender cómo dependen entre sí los microservicios.

**Independent Test**: se recorre la tabla "Comportamiento esperado ante fallas" apagando una pieza por vez y guardando la evidencia.

**Acceptance Scenarios**:

1. **Given** el servicio de clientes apagado, **When** se consultan clientes o un estado de cuenta, **Then** se recibe un error que dice que no hay comunicación con el microservicio de clientes, mientras facturas y saldo siguen respondiendo.
2. **Given** el servicio de facturación apagado, **When** se consultan facturas, **Then** se recibe un error claro, mientras la consulta de clientes sigue respondiendo.
3. **Given** el almacén principal apagado, **When** se pide un dato que aún tiene copia rápida, **Then** se responde con esa copia; **y When** se pide uno sin copia, **Then** se recibe un error claro.
4. **Given** la copia rápida apagada, **When** se consultan clientes, facturas, saldo o estado de cuenta, **Then** responden desde el almacén principal; **y When** se intenta un pago, **Then** se rechaza con un error claro y nada cambia.
5. **Given** una pieza apagada, **When** se vuelve a encender, **Then** sus funciones responden otra vez sin cambiar código ni datos.

---

### User Story 6 - Demostrar el flujo en una pantalla (Priority: P3)

El estudiante recorre todo el flujo desde una pantalla sencilla en el navegador.

**Why this priority**: facilita la exposición, pero las consultas ya se pueden demostrar sin ella.

**Independent Test**: desde el navegador se busca un cliente, se ve su estado de cuenta, se registra un pago y se ve el saldo nuevo.

**Acceptance Scenarios**:

1. **Given** el sistema encendido, **When** se hace una consulta, **Then** la pantalla muestra los datos, su origen y el tiempo de respuesta.
2. **Given** una pieza apagada, **When** se usa una función que la necesita, **Then** la pantalla muestra el error y sigue permitiendo usar las demás funciones.
3. **Given** un mismo origen que supera el límite de solicitudes, **When** envía otra, **Then** se le informa que hizo demasiadas solicitudes.

### Comportamiento esperado ante fallas

| Pieza apagada | Deja de funcionar | Sigue funcionando |
|---|---|---|
| Servicio de clientes | Clientes y estado de cuenta | Facturas, saldo y pagos |
| Servicio de facturación | Facturas, saldo, estado de cuenta y pagos | Clientes |
| Almacén principal | Pagos y toda consulta sin copia rápida | Consultas con copia rápida vigente |
| Copia rápida | Pagos, porque no se podría descartar el saldo viejo | Todas las consultas, siempre desde el almacén principal, y el paso por la entrada única sin límite de solicitudes |
| Entrada única | Todo acceso desde la pantalla | Los servicios siguen encendidos por dentro |

### Edge Cases

- Ciudad sin clientes: lista vacía, no un error.
- Ciudad escrita con otras mayúsculas o espacios al inicio o al final: mismo resultado.
- Identificador con formato inválido: se informa que la solicitud es incorrecta.
- Pago de cero, negativo o con método no permitido: se rechaza.
- Pago a una factura anulada, ya pagada o inexistente: se rechaza con su motivo.
- Pago sin clave contra duplicados: se rechaza.
- Misma clave con datos de pago distintos: se rechaza y se conserva el pago original.
- Dos pagos simultáneos que juntos superan el saldo: se acepta solo lo que no lo supera.
- Un servicio encendido que no contesta: se corta la espera y se informa el error.

## Clarifications

### Session 2026-12-15

- Q: ¿Qué pasa con las consultas si se apaga la copia rápida? → A: Siguen desde el almacén principal. Los pagos se rechazan hasta que vuelva.

## Requirements *(mandatory)*

### Functional Requirements

**Consultas**

- **FR-001**: El sistema DEBE listar clientes y permitir filtrarlos por ciudad.
- **FR-002**: El sistema DEBE mostrar los datos de contacto, la ciudad y el estado de un cliente.
- **FR-003**: El sistema DEBE mostrar las facturas de un cliente con número, concepto, fechas, total, pagado, saldo y estado.
- **FR-004**: El sistema DEBE mostrar el total facturado, el total pagado y el saldo pendiente, sin contar facturas anuladas.
- **FR-005**: El sistema DEBE entregar cliente, facturas y saldo en una sola consulta de estado de cuenta.

**Copia rápida**

- **FR-006**: Cada consulta de clientes, facturas o saldo DEBE indicar si vino de la copia rápida o del almacén principal, y su tiempo de respuesta.
- **FR-007**: Toda copia rápida DEBE vencer en el tiempo definido en `docs/alcance.md`.
- **FR-008**: Registrar un pago DEBE descartar las copias rápidas de facturas y saldo de ese cliente.

**Pagos**

- **FR-009**: El sistema DEBE registrar pagos parciales o totales con tarjeta, transferencia o alcancía.
- **FR-010**: El sistema DEBE rechazar todo pago que no sea mayor que cero, que supere el saldo o que sea de una factura anulada, ya pagada o inexistente.
- **FR-011**: El sistema DEBE exigir una clave por pago, para que repetir una solicitud no cobre dos veces.
- **FR-012**: El sistema DEBE impedir que pagos simultáneos superen el saldo.
- **FR-013**: El sistema DEBE actualizar el estado de la factura según lo pagado.

**Independencia y fallas**

- **FR-014**: Cada servicio DEBE guardar sus propios datos y obtener los ajenos preguntando al otro servicio.
- **FR-015**: Al apagar una pieza, el sistema DEBE comportarse como indica la tabla "Comportamiento esperado ante fallas".
- **FR-016**: Todo error por una pieza caída DEBE decir en español qué pieza falta, sin mostrar detalles internos ni datos inventados.
- **FR-017**: El sistema DEBE recuperarse solo cuando la pieza vuelve a encenderse.
- **FR-018**: DEBE existir un guion de demostración con los pasos, el resultado esperado y un lugar para la evidencia de cada falla.

**Acceso**

- **FR-019**: Todas las funciones DEBEN estar disponibles a través de la entrada única.
- **FR-020**: La entrada única DEBE limitar las solicitudes por origen e informar cuando se supera el límite.
- **FR-021**: El sistema DEBE ofrecer una pantalla sencilla para recorrer las consultas y registrar pagos.

### Key Entities

- **Cliente**: familia que organiza un evento. Nombres, apellidos, correo único, teléfono opcional, ciudad y estado (activo o inactivo).
- **Factura**: cobro a un cliente. Número único, concepto, total, fechas de emisión y vencimiento, y estado (emitida, pagada parcialmente, pagada o anulada). Un cliente tiene cero o más facturas.
- **Pago**: abono a una factura. Monto, método, fecha y clave contra duplicados. Una factura tiene cero o más pagos.
- **Saldo**: no se guarda, se calcula: total de la factura menos sus pagos. El del cliente suma sus facturas no anuladas.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: El saldo mostrado coincide al centavo con el cálculo manual en el 100 % de los clientes de prueba.
- **SC-002**: Al repetir 20 veces una consulta, la mediana del tiempo con copia rápida es menor que la mediana sin ella.
- **SC-003**: Después de un pago, la primera consulta siguiente muestra el saldo nuevo en el 100 % de los casos.
- **SC-004**: Enviar 10 veces el mismo pago con la misma clave deja un solo pago registrado.
- **SC-005**: Las cinco fallas de la tabla se demuestran y coinciden con lo esperado, con evidencia guardada de cada una.
- **SC-006**: Con una pieza apagada, el usuario recibe un resultado o un error claro en menos de 5 segundos.
- **SC-007**: Al encender de nuevo una pieza, sus funciones responden en menos de 60 segundos.
- **SC-008**: El flujo completo de la pantalla se demuestra en menos de 5 minutos.
- **SC-009**: Cada integrante puede explicar, con la tabla de fallas, por qué cada función se detiene o continúa.

## Assumptions

- Es una demostración local con datos ficticios. No incluye inicio de sesión, roles, crear o editar clientes, emitir o anular facturas, devoluciones ni cobros reales.
- La pieza se apaga a mano, una por vez. No se busca que el sistema siga completo ante cualquier falla.
- Un cliente desconocido para el servicio de facturación se muestra sin facturas y con saldo cero, porque ese servicio no guarda clientes. El estado de cuenta sí comprueba que exista.
- Un cliente inactivo puede consultarse y pagar lo que debe.
- Si el servicio de clientes está apagado, el estado de cuenta falla completo en lugar de mostrarse a medias.
- El límite inicial es de 10 solicitudes por segundo por origen, con picos de hasta 20.
- Una factura vencida no cambia de estado ni genera recargos.
- Los nombres técnicos, rutas, tiempos de la copia rápida y puertos están en `docs/alcance.md` y se detallarán en el plan.
