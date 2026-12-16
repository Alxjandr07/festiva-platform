# Festiva · demo de microservicios con caché Redis

Apartado de Festiva para la evaluación de Construcción de Software:
**consulta de clientes, facturas y saldo** con dos microservicios (identity-service y
payment-service), PostgreSQL con una base por servicio, caché en Redis y un API Gateway.

El alcance completo (modelo de datos, endpoints, claves de Redis y plan por partes) está en
[`docs/alcance.md`](docs/alcance.md).

## Requisitos en cada computadora

| Herramienta | Versión | Para qué |
|---|---|---|
| Git | reciente | clonar y versionar |
| Docker Desktop | reciente (con Docker Compose) | levantar PostgreSQL, Redis y los servicios |
| Java JDK | 21 | compilar los servicios (desde la Parte 2) |
| IntelliJ IDEA o VS Code | — | editar el código |

Maven no hace falta instalarlo: cada servicio trae su propio `mvnw` (desde la Parte 2).

## Parte 1 · Levantar la infraestructura

```bash
cd festiva-platform/infra
cp .env.example .env          # en Windows (PowerShell): copy .env.example .env
# Abrir infra/.env y cambiar las contraseñas

docker compose up -d          # descarga las imágenes y levanta postgres y redis
docker compose ps             # ambos deben decir "healthy"
```

### Comprobar que se crearon las dos bases

```bash
docker compose exec postgres psql -U postgres -c "\l"
```

Deben aparecer `identity_db` (dueño `identity_user`) y `payment_db` (dueño `payment_user`).

### Comprobar que cada servicio solo entra a su base

```bash
# identity_user SÍ entra a identity_db
docker compose exec postgres psql -U identity_user -d identity_db -c "select current_user"

# identity_user NO entra a payment_db  → "User does not have CONNECT privilege"
docker compose exec postgres psql -U identity_user -d payment_db -c "select 1"
```

### Comprobar Redis

```bash
docker compose exec redis sh -c 'redis-cli -a $REDIS_PASSWORD --no-auth-warning ping'   # PONG
```

## Problemas frecuentes

| Problema | Solución |
|---|---|
| `identity_db` no aparece | El volumen ya existía antes del script. Ejecutar `docker compose down -v` (borra los datos de prueba) y `docker compose up -d` |
| `port is already allocated` en 5433 o 6379 | Otro programa usa ese puerto. Cambiar el número de la izquierda en `ports` |
| El script falla con `\r: command not found` | El archivo `.sh` tiene fin de línea de Windows. El `.gitattributes` lo evita; si pasa, en VS Code cambiar "CRLF" a "LF" abajo a la derecha y guardar |
| `Falta la variable IDENTITY_DB_PASSWORD` | No se creó `infra/.env` o está vacío |

## Estructura

```
festiva-platform/
├── docs/alcance.md             definición del apartado
├── infra/
│   ├── docker-compose.yml      postgres + redis (los servicios se agregan en las partes 2-5)
│   ├── .env.example            variables sin valores reales
│   └── postgres/init/
│       └── 01-crear-bases.sh   crea identity_db y payment_db con su usuario
├── services/                   identity-service y payment-service (partes 2-4)
└── gateway/                    api-gateway (parte 5)
```
