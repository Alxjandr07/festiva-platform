# Implementation Plan: Interfaz nueva y apartado Actividad

**Spec**: [spec.md](./spec.md)

Solo cambia `gateway/api-gateway/src/main/resources/`: HTML, CSS y módulos de JavaScript sin
librerías, servidos por el gateway. El registro se guarda en `localStorage`.

| Archivo | Contenido |
|---|---|
| `index.html`, `estilos.css` | Estructura y aspecto |
| `comun.js` | Solicitudes, registro y estado de las piezas |
| `recorrido.js` | Explicación y pasos de cada acción |
| `cuentas.js`, `actividad.js` | Los dos apartados |
| `app.js` | Cambio de apartado y estado de las piezas |

**Constitution Check**: cumple I a VII. No agrega herramientas, no cambia el negocio y hace más visibles las fallas.
