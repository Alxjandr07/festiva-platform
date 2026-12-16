# Research: Estado de cuenta del cliente

## 1. Versión de Spring Boot

- **Decision**: Spring Boot 3.5.16 con Spring Cloud 2025.0.3.
- **Rationale**: la constitución fija Spring Boot 3. Es la última 3.5 publicada al 2026-12-15 y ese
  Spring Cloud está construido sobre la línea 3.5.
- **Alternatives considered**: Spring Boot 4.x, que es lo que hoy ofrece Spring Initializr. La 3.5
  terminó su soporte gratuito el 2026-06-30. Sirve para una demostración local, pero el sistema
  completo debería evaluar la 4.x. Cambiarla aquí exige una enmienda del equipo.
- **Consequence**: los proyectos no se generan con Initializr; se escribe su `pom.xml`.

## 2. Caché con RedisTemplate

- **Decision**: `StringRedisTemplate` con JSON, en una clase de caché por servicio.
- **Rationale**: permite saber si hubo `HIT` o `MISS` y leer las claves con `redis-cli`.
- **Alternatives considered**: `@Cacheable`, más corto, pero oculta justo lo que hay que mostrar.

## 3. Redis apagado

- **Decision**: comandos con límite de 500 ms y rechazo inmediato si no hay conexión. Las lecturas
  tratan el fallo como `MISS`; los pagos responden 503.
- **Rationale**: cumple lo decidido en la especificación y evita acumular esperas.
- **Alternatives considered**: permitir pagos sin Redis. Se descartó porque, al volver, Redis podría
  mostrar el saldo anterior al pago.

## 4. PostgreSQL apagado

- **Decision**: espera máxima de conexión de 2 s, límite de lectura del controlador de 3 s y
  respuesta 503. Contenedores con `restart: unless-stopped`.
- **Rationale**: lo que está en caché se responde sin tocar la base; lo demás falla pronto.
- **Consequence**: un servicio que *arranca* sin base no puede migrar; se reinicia hasta encontrarla.

## 5. Llamada entre servicios

- **Decision**: `RestClient` con 1 s para conectar y 3 s para leer. Primero se pide el cliente y, si
  falla, no se consulta nada más. Un 503 de identity-service conserva su campo `pieza`.
- **Rationale**: es la opción síncrona incluida en Spring y deja visible la dependencia.
- **Alternatives considered**: OpenFeign y circuit breaker. Agregan piezas sin cambiar lo que se aprende.

## 6. Pagos simultáneos y repetidos

- **Decision**: bloqueo `PESSIMISTIC_WRITE` sobre la factura y clave única en la tabla `pago`. Redis
  guarda `idem:{clave}` 24 h solo como atajo.
- **Rationale**: la garantía queda en PostgreSQL y no depende de una copia temporal.
- **Alternatives considered**: bloqueo optimista, que obliga a reintentar; y solo Redis, que pierde la
  garantía cuando vence la clave.

## 7. Gateway

- **Decision**: `spring-cloud-starter-gateway-server-webflux`, `RequestRateLimiter` por IP (10 por
  segundo, picos de 20) y respuesta máxima de 4 s. Un manejador propio convierte el fallo de conexión
  en un 503 que nombra el servicio.
- **Rationale**: el limitador ya usa Redis. Si Redis cae, las consultas deben pasar.
- **Por comprobar**: que el limitador deje pasar sin Redis y sin demora, en la fase 5.

## 8. Pruebas

- **Decision**: unitarias para las reglas de pago; Testcontainers para bloqueo, idempotencia y caché;
  `demo/probar-fallas.ps1` para las fallas con los contenedores reales.
- **Rationale**: las pruebas son recomendadas, así que cubren solo lo que más importa.
- **Nota**: Spring Boot 3.5.16 trae Testcontainers 1.21.4. Hay que confirmar que funcione con
  Docker 29 en la fase 2.

## 9. Imágenes y salud

- **Decision**: Dockerfile de dos etapas: compila con `maven:3.9-eclipse-temurin-21` y ejecuta con
  `eclipse-temurin:21-jre-alpine`. Salud con `/actuator/health/liveness`.
- **Rationale**: nadie necesita compilar antes de levantar todo. La salud `liveness` no incluye
  Redis ni PostgreSQL, así que el servicio sigue sano aunque caiga una dependencia.
