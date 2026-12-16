# Quickstart: comprobar el estado de cuenta

Comandos para PowerShell, desde `festiva-platform\infra`. Contrato en
[contracts/api.yaml](./contracts/api.yaml) y datos en [data-model.md](./data-model.md).

## Preparar

Requisito: Docker Desktop encendido e `infra/.env` creado a partir de `.env.example`.

```powershell
docker compose up -d --build --wait
```

Esperado: `postgres`, `redis`, `identity-service`, `payment-service` y `api-gateway` en *healthy*.

`{id}` es el UUID de un cliente de prueba y `{facturaId}` el de una factura con saldo.

## 1. Caché: MISS y luego HIT

```powershell
curl.exe -i "http://localhost:8080/api/v1/clientes?ciudad=Guayaquil"
```

Ejecutarlo dos veces en menos de 2 minutos. Esperado: `X-Cache: MISS`, luego `X-Cache: HIT`.

```powershell
docker compose exec redis sh -c 'redis-cli -a "$REDIS_PASSWORD" --no-auth-warning --scan --pattern "cache:*"'
```

Esperado: aparece `cache:clientes:guayaquil`. El compose debe pasar `REDIS_PASSWORD` al contenedor.

## 2. Estado de cuenta

```powershell
curl.exe -i "http://localhost:8080/api/v1/clientes/{id}/estado-cuenta"
```

Esperado: cliente, facturas, saldo y `origenes` en una sola respuesta.

## 3. Pago que borra la caché

```powershell
$pago = @{ facturaId = '{facturaId}'; montoCentavos = 1000; metodo = 'TARJETA' } | ConvertTo-Json
```

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/v1/pagos" -Headers @{ 'Idempotency-Key' = 'demo-1' } -ContentType 'application/json' -Body $pago
```

Esperado: el saldo siguiente llega con `MISS` y $10,00 menos. Repetir el pago con `demo-1` devuelve
el mismo `id` y no cambia el saldo.

## 4. Fallas

Apagar una pieza, probar, encenderla y volver a probar:

```powershell
docker compose stop identity-service
```

```powershell
docker compose start identity-service
```

| Se apaga | Debe fallar con 503 | Debe seguir con 200 |
|---|---|---|
| `identity-service` | clientes, estado-cuenta | facturas, saldo, pagos |
| `payment-service` | facturas, saldo, estado-cuenta, pagos | clientes |
| `postgres` | pagos y consultas sin caché | consultas con caché vigente |
| `redis` | pagos | todas las consultas, siempre `MISS` |
| `api-gateway` | `localhost:8080` no responde | `localhost:8081` y `localhost:8085` |

Cada error debe llegar en menos de 5 s y nombrar la `pieza`. Cada pieza debe recuperarse en menos de
60 s. Para PostgreSQL, hacer primero la consulta que debe quedar en caché.

Todas las fallas, con la evidencia guardada en `demo/evidencias/`:

```powershell
powershell -ExecutionPolicy Bypass -File ..\demo\probar-fallas.ps1
```

## 5. Pantalla

Abrir <http://localhost:8080> y seguir `demo/guion.md`.
