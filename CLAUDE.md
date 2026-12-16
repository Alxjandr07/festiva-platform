# Contexto del proyecto para Claude Code

## Quiénes somos y qué es esto
- Estudiantes de Ingeniería de Software, UTEQ (Ecuador), materia **Construcción de Software** (Ing. Vicuña Pino Ariosto Eugenio).
- Grupo: Beltrán Montiel Fred Adrian, Cajas Ibarra Irvin Marcelo, Tejada Bajaña Luis Alejandro.
- Proyecto: **Festiva**, plataforma de eventos y proveedores (la familia organiza su evento, contrata proveedores, paga por partes).
- Para la evaluación, el docente pidió un apartado pequeño **funcionando con microservicios y caché Redis**.
  Tema asignado: **select a las tablas clientes y facturas/saldo**.
- La definición completa está en `docs/alcance.md`. **Léela antes de programar** y respétala.

## Equipo del usuario
- Windows 11 x64, PowerShell. Tiene VirtualBox y Android Studio.
- Hay que verificar o instalar: Git, JDK 21 (Temurin), Docker Desktop (con WSL2), IDE opcional.
- Instalación sugerida con winget (PowerShell como administrador):
  `wsl --install`, `winget install -e --id Git.Git`, `winget install -e --id EclipseAdoptium.Temurin.21.JDK`,
  `winget install -e --id Docker.DockerDesktop`. Luego reiniciar y abrir Docker Desktop.

## Stack (no cambiar)
- Java 21 + Spring Boot 3 (Maven con `mvnw`), Spring Data JPA, Flyway, Spring Data Redis (RedisTemplate).
- PostgreSQL 16 (una base por servicio en el mismo contenedor), Redis 7, Spring Cloud Gateway.
- Docker Compose en `infra/docker-compose.yml` (nombre de proyecto `festiva`, red `festiva-net`).
- Versión opcional en tres máquinas virtuales con VirtualBox: `infra/vm-*.yml` y `docs/maquinas-virtuales.md`.

## Convenciones (no cambiar)
- Ids UUID; dinero en centavos (BIGINT) + moneda `USD`; fechas en UTC.
- Estados con CHECK: cliente ACTIVO/INACTIVO; factura EMITIDA/PAGADA_PARCIAL/PAGADA/ANULADA; pago TARJETA/TRANSFERENCIA/ALCANCIA.
- Número de factura formato SRI `001-001-000000123`.
- **Sin claves foráneas entre servicios**: `factura.cliente_id` es solo referencia; payment-service pide el cliente por HTTP a `http://identity-service:8080`.
- Cada servicio usa solo su base y su usuario (`identity_user`/`identity_db`, `payment_user`/`payment_db`). Contraseñas por variables de entorno desde `infra/.env` (nunca en el código ni en git).
- Caché visible: cada GET con caché devuelve cabecera `X-Cache: HIT|MISS`. Claves y TTL según `docs/alcance.md`
  (`cache:cliente:{id}` 10 min, `cache:clientes:{ciudad}` 2 min, `cache:facturas:{clienteId}` 5 min, `cache:saldo:{clienteId}` 1 min, `idem:{clave}` 24 h).
- `POST /api/v1/pagos` exige cabecera `Idempotency-Key`, no permite pagar más que el saldo y borra la caché de facturas y saldo de ese cliente.
- Puertos: gateway 8080, identity 8081, payment 8085, Postgres 5433 (desde la PC), Redis 6379. Dentro de Docker todos los servicios escuchan en 8080.
- Nombres, comentarios, mensajes y README en **español**.

## Estructura
```
festiva-platform/
├── docs/alcance.md
├── infra/ (docker-compose.yml, .env.example, postgres/init/01-crear-bases.sh)
├── services/identity-service   (Parte 2)
├── services/payment-service    (Partes 3 y 4)
└── gateway/api-gateway         (Parte 5)
```

## Plan por partes (ir una a la vez y probar antes de seguir)
1. **Hecha:** infraestructura (Postgres con dos bases, Redis). Probar con `docker compose up -d` y `docker compose ps`.
2. identity-service: tabla `cliente` (Flyway V1 + datos de prueba V2: ~10 clientes de Quevedo, Guayaquil, Quito), endpoints `GET /api/v1/clientes?ciudad=` y `GET /api/v1/clientes/{id}`, caché Redis, Dockerfile, servicio en el compose.
3. payment-service: tablas `factura` y `pago` (datos de prueba con facturas emitidas, parciales, pagadas y una anulada para los mismos UUID de clientes), endpoints de facturas y saldo con caché.
4. Estado de cuenta (llama a identity-service con timeout y respuesta clara si no responde) y `POST /api/v1/pagos` con idempotencia e invalidación de caché.
5. api-gateway: rutas a ambos servicios y límite de peticiones con Redis.
6. Página HTML simple servida por el gateway + guion de demostración (MISS→HIT, tiempos, `redis-cli KEYS cache:*`, pago que invalida la caché).

## Cómo trabajar conmigo
- Explica en pocas palabras qué vas a hacer antes de hacerlo y dame los comandos para PowerShell.
- Después de cada parte, ejecuta o dime cómo probarla (curl / `Invoke-RestMethod`) y muéstrame el resultado esperado.
- No cambies el stack ni las convenciones sin preguntarme.
- Los archivos `.sh` deben quedar con fin de línea LF (ya lo asegura `.gitattributes`).
