# Implementation Plan: Festiva en tres máquinas virtuales

**Branch**: `002-maquinas-virtuales` | **Spec**: [spec.md](./spec.md)

## Summary

Cada máquina ejecuta Docker con su propio archivo Compose, que reutiliza con `extends` las piezas de
`infra/docker-compose.yml`. La variable `COMPOSE_FILE` de `infra/.env` elige el archivo.

| Máquina | Archivo | IP | Piezas |
|---|---|---|---|
| datos | `infra/vm-datos.yml` | 192.168.56.10 | PostgreSQL (5433) |
| cache | `infra/vm-cache.yml` | 192.168.56.20 | Redis (6379) |
| servicios | `infra/vm-servicios.yml` | 192.168.56.50 | gateway, identity-service y payment-service |

## Constitution Check

| Principio | Cumple |
|---|---|
| I. Dueño de sus datos | Sí: las mismas dos bases y usuarios |
| II y III. Dinero y caché | Sí: el código de negocio no cambia |
| IV. Secretos | Sí: cada máquina tiene su `infra/.env` |
| V. Partes comprobadas | Sí: se prueba con tres máquinas simuladas antes de crear las reales |
| VI. Simple | Sí: no se copian definiciones ni se agregan herramientas |
| VII. Fallas | Sí: se repite la tabla de fallas cortando la red |

La constitución pasa a 1.2.0 para admitir los archivos por máquina.

## Decisiones

- **Docker dentro de cada máquina**, en lugar de instalar PostgreSQL, Redis y Java a mano: mismas versiones y mismo script de inicio.
- **`COMPOSE_FILE` en `.env`**: los comandos son iguales en todas partes.
- **Red solo anfitrión más NAT**: la primera une las máquinas con Windows; la segunda da Internet para instalar.
