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

## Arranque rápido

Con Docker Desktop encendido, en PowerShell desde `festiva-platform\infra`. La primera vez se crea `.env` y
se cambian sus contraseñas (si `.env` ya existe, saltar este paso):

```powershell
copy .env.example .env
```

```powershell
docker compose up -d --build --wait
```

Abrir <http://localhost:8080>. La primera vez descarga y compila todo: tardó casi
3 minutos en una PC que ya tenía parte de las descargas, y puede tardar más en otra.

Para exponer, seguir [`demo/guion.md`](demo/guion.md). Las secciones siguientes explican cada parte por separado.

Para apagar sin borrar los datos:

```powershell
docker compose stop
```

También se puede repartir en tres máquinas virtuales (datos, caché y servicios), con el mismo código:
[`docs/maquinas-virtuales.md`](docs/maquinas-virtuales.md).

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

## Parte 2 · identity-service (clientes)

Comandos para PowerShell, desde `festiva-platform\infra`:

```powershell
docker compose up -d --build --wait
```

### Ver la caché

Ejecutar dos veces seguidas. La primera trae `X-Cache: MISS` (PostgreSQL) y la segunda `X-Cache: HIT` (Redis):

```powershell
curl.exe -i "http://localhost:8081/api/v1/clientes/c0000000-0000-4000-8000-000000000001"
```

```powershell
curl.exe -i "http://localhost:8081/api/v1/clientes?ciudad=Guayaquil"
```

La primera consulta después de encender el servicio tarda más, porque Java todavía está cargando.

### Apagar Redis: todo sigue, pero sin caché

```powershell
docker compose stop redis
```

Repetir la consulta: responde `200`, siempre con `MISS`. Para encenderlo:

```powershell
docker compose start redis
```

En unos segundos (menos de un minuto) vuelve a aparecer `HIT`.

### Apagar PostgreSQL: solo responde lo que está en caché

Consultar primero el cliente `...001` para dejarlo en Redis y luego apagar la base:

```powershell
docker compose stop postgres
```

El cliente `...001` responde con `HIT`. Otro que no se haya consultado en los últimos 10 minutos da `503`:

```powershell
curl.exe -i "http://localhost:8081/api/v1/clientes/c0000000-0000-4000-8000-000000000002"
```

```json
{"codigo":"PIEZA_NO_DISPONIBLE","mensaje":"La base de datos no está disponible","pieza":"postgres"}
```

```powershell
docker compose start postgres
```

### Resultados medidos (2026-12-15)

| Prueba | Resultado |
|---|---|
| Redis apagado | `200` con `MISS`, en menos de 20 ms |
| PostgreSQL apagado, cliente en caché | `200` con `HIT`, en 12 ms |
| PostgreSQL apagado, cliente sin caché | `503` en 2,0 s |
| Recuperación al encender | Redis 11 s, PostgreSQL 8 s |

### Pruebas automáticas

Con Docker Desktop encendido, desde `services\identity-service`:

```powershell
.\mvnw.cmd verify
```

## Parte 3 · payment-service (facturas y saldo)

Los montos van en centavos: `60000` son $600,00. Desde `festiva-platform\infra`:

```powershell
curl.exe -i "http://localhost:8085/api/v1/clientes/c0000000-0000-4000-8000-000000000001/facturas"
```

```powershell
curl.exe -i "http://localhost:8085/api/v1/clientes/c0000000-0000-4000-8000-000000000001/saldo"
```

Esperado: `facturadoCentavos` 100000, `pagadoCentavos` 40000 y `saldoCentavos` 60000. La factura anulada
de $300,00 aparece en la lista, pero no suma en el saldo.

### Comprobar el saldo contra la base

```powershell
docker compose exec postgres psql -U postgres -d payment_db -c "select f.numero, f.estado, f.total_centavos, coalesce(sum(p.monto_centavos), 0) as pagado from factura f left join pago p on p.factura_id = f.id where f.cliente_id = 'c0000000-0000-4000-8000-000000000001' group by f.id"
```

### Apagar identity-service: facturas y saldo siguen

```powershell
docker compose stop identity-service
```

Repetir las dos consultas: siguen dando `200`, porque payment-service no necesita a identity-service para
leer sus propias tablas. Para encenderlo:

```powershell
docker compose start identity-service
```

### Resultados medidos (2026-12-15)

| Prueba | Resultado |
|---|---|
| Saldo de los 10 clientes contra SQL | Los 10 coinciden al centavo |
| identity-service apagado | `200`, facturas y saldo siguen |
| Redis apagado | `200` con `MISS` |
| PostgreSQL apagado, dato en caché | `200` con `HIT` |
| PostgreSQL apagado, dato sin caché | `503` en 2,0 s, `"pieza":"postgres"` |

## Parte 4 · Estado de cuenta y pagos

### Estado de cuenta: un servicio le pregunta al otro

```powershell
curl.exe -i "http://localhost:8085/api/v1/clientes/c0000000-0000-4000-8000-000000000008/estado-cuenta"
```

payment-service pone las facturas y el saldo, y le pide el cliente a identity-service por HTTP. El campo
`origenes` dice de dónde vino cada parte. La primera consulta después de encender puede tardar unos
3 segundos; conviene hacer una antes de exponer.

Con identity-service apagado, el estado de cuenta falla, pero las facturas y los pagos siguen:

```powershell
docker compose stop identity-service
```

```json
{"codigo":"PIEZA_NO_DISPONIBLE","mensaje":"No hay comunicación con el microservicio de clientes","pieza":"identity-service"}
```

```powershell
docker compose start identity-service
```

### Registrar un pago de $20,00

```powershell
$pago = @{ facturaId = 'f0000000-0000-4000-8000-000000000016'; montoCentavos = 2000; metodo = 'TARJETA' } | ConvertTo-Json
```

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8085/api/v1/pagos" -Headers @{ 'Idempotency-Key' = 'pago-1' } -ContentType 'application/json' -Body $pago
```

Consultar el saldo antes y después: el siguiente llega con `MISS` y $20,00 menos. Al repetir el pago con
la misma clave se devuelve el mismo `id` y no se cobra otra vez. Para otro pago, usar otra clave.

| Respuesta | Cuándo |
|---|---|
| `201` | Pago registrado |
| `200` | Repetición: se devuelve el pago original |
| `400` | Monto inválido o falta `Idempotency-Key` |
| `404` | La factura no existe |
| `409` | La clave ya se usó con otros datos |
| `422` | Supera el saldo, o la factura está anulada o pagada |
| `503` | Falta una pieza; el campo `pieza` dice cuál |

### Resultados medidos (2026-12-15)

| Prueba | Resultado |
|---|---|
| identity-service apagado | Estado de cuenta `503` en 2,8 s o menos; facturas y pagos siguen |
| Redis apagado | Pago rechazado con `503` y nada cambia; las consultas siguen |
| PostgreSQL apagado | Pago `503` en 2,0 s; el estado de cuenta en caché sigue |
| 10 solicitudes a la vez con la misma clave | Un solo pago |
| 8 pagos de $200 a la vez sobre $620 | Se aceptan 3 |
| La misma prueba **sin** bloquear la factura | Cobró $1.000 de $620: por eso existe el bloqueo |

Para volver a los datos iniciales (borra **todos** los datos locales de Festiva):

```powershell
docker compose down -v
```

```powershell
docker compose up -d --wait
```

## Parte 5 · api-gateway y evidencia de fallas

El gateway es la entrada única: todo lo anterior también responde por `localhost:8080`, sin saber en qué
servicio está cada cosa.

```powershell
curl.exe -i "http://localhost:8080/api/v1/clientes/c0000000-0000-4000-8000-000000000008/estado-cuenta"
```

| Ruta | La atiende |
|---|---|
| `/api/v1/clientes` y `/api/v1/clientes/{id}` | identity-service |
| `.../facturas`, `.../saldo`, `.../estado-cuenta` y `/api/v1/pagos` | payment-service |

### Límite de peticiones

Cada IP puede hacer 10 solicitudes por segundo, con picos de 20. Esto lanza 60 casi a la vez:

```powershell
curl.exe -s -Z --parallel-immediate -o NUL -w "%{http_code}\n" "http://localhost:8080/api/v1/clientes?n=[1-60]" | Group-Object -NoElement
```

Esperado: unas 20 con `200` y las demás con `429`. La cuenta se lleva en Redis; si Redis se apaga, el
gateway deja pasar las consultas sin límite.

### Probar las cinco fallas y guardar la evidencia

Con todo encendido, desde `festiva-platform`:

```powershell
powershell -ExecutionPolicy Bypass -File demo\probar-fallas.ps1
```

Apaga una pieza por vez, compara cada función con lo esperado, la enciende, mide la recuperación y guarda
el resultado en `demo/evidencias/`. Tarda alrededor de 2 minutos y registra unos pagos de 1 centavo del
cliente `...006`. `-ExecutionPolicy Bypass` vale solo para esa ejecución; no cambia la configuración de Windows.

| Pieza apagada | Deja de funcionar | Sigue funcionando |
|---|---|---|
| identity-service | Cliente, estado de cuenta | Facturas, saldo, pagos |
| payment-service | Facturas, saldo, estado de cuenta, pagos | Cliente |
| PostgreSQL | Pagos y lo que no esté en caché | Lo que esté en caché |
| Redis | Pagos | Todas las consultas, sin caché |
| api-gateway | Todo por `localhost:8080` | Los servicios, por 8081 y 8085 |

## Parte 6 · Pantalla, medición y guion

La pantalla está en <http://localhost:8080> y tiene dos apartados:

- **Cuentas**: clientes, saldo, facturas y pagos, con el origen de cada dato (`HIT` o `MISS`). **Repetir el
  último** envía otra vez el mismo pago para ver que no se cobra dos veces.
- **Actividad**: cada acción con su recorrido paso a paso, tiempos, claves de Redis y datos enviados y
  recibidos. Se descarga para Excel. El registro se guarda en el navegador (últimas 200 acciones) y el
  recorrido se reconstruye con lo que dice cada respuesta.

Los banderines de arriba muestran el último estado observado de cada pieza, no una revisión continua.

Para comparar Redis con PostgreSQL, desde `festiva-platform`:

```powershell
powershell -ExecutionPolicy Bypass -File demo\medir-cache.ps1
```

| Consulta (mediana de 20) | PostgreSQL | Redis |
|---|---|---|
| Cliente | 5,11 ms | 1,31 ms |
| Facturas | 6,88 ms | 2,03 ms |
| Saldo | 5,83 ms | 1,31 ms |

Es el tiempo dentro del servicio, con pocos datos y todo en la misma computadora.

## Problemas frecuentes

| Problema | Solución |
|---|---|
| `identity_db` no aparece | El volumen ya existía antes del script. Ejecutar `docker compose down -v` (borra los datos de prueba) y `docker compose up -d` |
| `port is already allocated` en 5433 o 6379 | Otro programa usa ese puerto. Cambiar el número de la izquierda en `ports` |
| El script falla con `\r: command not found` | El archivo `.sh` tiene fin de línea de Windows. El `.gitattributes` lo evita; si pasa, en VS Code cambiar "CRLF" a "LF" abajo a la derecha y guardar |
| `Falta la variable IDENTITY_DB_PASSWORD` | No se creó `infra/.env` o está vacío |
| La primera consulta tarda 2 o 3 segundos | Java está cargando. Hacer una consulta antes de exponer |
| `la ejecución de scripts está deshabilitada` | Ejecutar el script con `powershell -ExecutionPolicy Bypass -File ...`, como está escrito arriba |
| Docker no arranca y WSL da `REGDB_E_CLASSNOTREG` | La instalación de WSL está dañada. Instalar el `.msi` oficial de WSL y reiniciar |
| Cambié `.env` y los servicios ya no entran a la base | Las contraseñas se crean una sola vez, con el volumen. Volver a la anterior o ejecutar `docker compose down -v` (borra los datos de prueba) |

## Estructura

```
festiva-platform/
├── docs/alcance.md             definición del apartado
├── infra/
│   ├── docker-compose.yml      las cinco piezas
│   ├── vm-*.yml                qué corre en cada máquina virtual
│   ├── vm-configurar.sh        nombre, IP y papel de cada máquina virtual
│   ├── .env.example            variables sin valores reales
│   └── postgres/init/
│       └── 01-crear-bases.sh   crea identity_db y payment_db con su usuario
├── services/                   identity-service y payment-service (partes 2-4)
├── gateway/                    api-gateway y la pantalla (partes 5-6)
├── demo/                       guion, scripts y evidencias
└── specs/001-estado-cuenta/    especificación, plan y tareas de Spec Kit
```
