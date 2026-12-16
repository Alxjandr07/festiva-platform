# Guion de la demostración

Duración: unos 10 minutos. Hace falta la pantalla en <http://localhost:8080> y una PowerShell abierta en
`festiva-platform\infra`.

## Antes de que llegue el ingeniero

1. Abrir Docker Desktop y encender todo:

```powershell
docker compose up -d --wait
```

2. Abrir la pantalla, elegir a **Santiago Guamán Pérez** y esperar su estado de cuenta. La primera
   consulta después de encender es lenta, porque Java todavía está cargando.
3. Esperar un minuto y medio sin tocar nada, para que el saldo salga de la caché.

## 1. Qué es cada pieza (1 min)

```text
Navegador → api-gateway (8080) ─┬→ identity-service (clientes) ──→ identity_db
                                └→ payment-service (facturas) ───→ payment_db
                                       └→ identity-service, para el estado de cuenta
Los dos servicios guardan copias en Redis.
```

**Explicar:** cada servicio es un programa aparte con su propia base. payment-service no puede leer la
tabla `cliente`: se la pide a identity-service por HTTP.

## 2. La caché (2 min)

| Hacer | Debe verse |
|---|---|
| Pulsar **Solo saldo** | `MISS`: vino de PostgreSQL |
| Pulsarlo otra vez | `HIT`: vino de Redis, con menos tiempo |

**Explicar:** la copia del saldo dura 60 segundos. Si no está en Redis, el servicio lee la base y guarda
la copia para el siguiente. Medición con 20 consultas: carpeta `demo/evidencias`, archivo `cache-…`.

## 3. Un pago (2 min)

| Hacer | Debe verse |
|---|---|
| Pagar $20,00 de la factura que termina en 116 | El saldo baja $20,00 y llega con `MISS` |
| Pulsar **Repetir el último** | El saldo no cambia: no se cobró dos veces |

**Explicar:** al pagar se borra la copia de Redis; si no, se vería el saldo viejo. La repetición se
reconoce porque lleva la misma clave (`Idempotency-Key`).

## 4. Desconectar piezas (4 min)

Para cada una: apagar, probar en la pantalla, leer la columna **Pieza que falta** y volver a encender.

### Sin identity-service

```powershell
docker compose stop identity-service
```

Pulsar **Estado de cuenta**: falla y nombra a `identity-service`. Pulsar **Solo facturas** y **Solo
saldo**: funcionan.

```powershell
docker compose start identity-service
```

**Explicar:** se cayó una parte, no todo. Esa es la ventaja de separar los servicios. El estado de cuenta
falla porque necesita a los dos.

### Sin Redis

```powershell
docker compose stop redis
```

Pulsar **Estado de cuenta** dos veces: funciona, siempre con `MISS`. Pagar $5,00: se rechaza.

```powershell
docker compose start redis
```

**Explicar:** Redis solo guarda copias, así que las consultas siguen desde la base. El pago se rechaza
porque no se podría borrar la copia vieja del saldo.

### Sin PostgreSQL

Pulsar **Estado de cuenta** justo antes de apagar, para que quede en caché:

```powershell
docker compose stop postgres
```

Pulsar **Estado de cuenta** otra vez, antes de un minuto: responde con `HIT`. Elegir a otro cliente que no
se haya consultado: falla y nombra a `postgres`.

```powershell
docker compose start postgres
```

**Explicar:** sin la base solo queda lo que estaba copiado, y por poco tiempo.

### Sin gateway

```powershell
docker compose stop api-gateway
```

Pulsar cualquier botón: no hay conexión. Los servicios siguen vivos por dentro:

```powershell
curl.exe -i "http://localhost:8085/api/v1/clientes/c0000000-0000-4000-8000-000000000008/saldo"
```

```powershell
docker compose start api-gateway
```

**Explicar:** es la entrada única, y por eso también un punto único de falla. En un sistema grande se
ponen varios.

Cada pieza tarda hasta unos 15 segundos en recuperarse. Esperar antes de pasar a la siguiente.

## 5. Evidencia (1 min)

Abrir `demo/evidencias`: el resultado de las cinco fallas (`fallas-…`), la medición de la caché y las
capturas.

## Preguntas probables

| Pregunta | Respuesta corta |
|---|---|
| ¿Por qué dos bases y no una? | Para que un servicio pueda cambiar sus tablas sin dañar al otro |
| Entonces, ¿por qué al apagar PostgreSQL fallan los dos? | En la demo las dos bases están en el mismo servidor. En producción irían separadas |
| ¿Y si Redis guarda un saldo viejo? | Cada pago borra la copia, y de todos modos vence en 60 segundos |
| ¿Y si dos personas pagan la misma factura a la vez? | La factura se bloquea mientras se registra un pago; el segundo espera y se revisa con el saldo nuevo |
| ¿Por qué tarda en dar el error? | El servicio espera un tiempo máximo antes de rendirse: 1 s al conectar con otro servicio y 2 s con la base |
| ¿Qué pasa con muchas solicitudes? | El gateway acepta 10 por segundo por IP, con picos de 20; las demás reciben `429` |

## Registro de la exposición

| Paso | Salió como se esperaba | Observación |
|---|---|---|
| Caché | | |
| Pago | | |
| Sin identity-service | | |
| Sin Redis | | |
| Sin PostgreSQL | | |
| Sin gateway | | |
