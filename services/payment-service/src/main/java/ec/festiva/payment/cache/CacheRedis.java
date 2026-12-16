package ec.festiva.payment.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ec.festiva.payment.error.PiezaNoDisponibleException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Caché de consultas: primero busca en Redis y, si no está, va a la base y guarda una copia.
 * Si Redis está apagado la consulta sigue funcionando, siempre desde la base.
 * Los métodos "Obligatorio" son para los pagos: si Redis está apagado, el pago no puede continuar.
 */
@Component
public class CacheRedis {

    private static final Logger log = LoggerFactory.getLogger(CacheRedis.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    public CacheRedis(StringRedisTemplate redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    public <T> Resultado<T> obtener(String clave, Duration ttl, TypeReference<T> tipo, Supplier<T> base) {
        String copia;
        try {
            copia = redis.opsForValue().get(clave);
        } catch (DataAccessException e) {
            log.warn("Redis no responde; se consulta la base: {}", e.getMessage());
            return new Resultado<>(base.get(), false);   // no se intenta guardar: tampoco respondería
        }

        if (copia != null) {
            try {
                return new Resultado<>(json.readValue(copia, tipo), true);
            } catch (JsonProcessingException e) {
                log.warn("La copia de {} no se puede leer; se reemplaza", clave);
            }
        }

        T datos = base.get();
        guardar(clave, ttl, datos);
        return new Resultado<>(datos, false);
    }

    public <T> Optional<T> leerObligatorio(String clave, Class<T> tipo) {
        try {
            String copia = redis.opsForValue().get(clave);
            return copia == null ? Optional.empty() : Optional.of(json.readValue(copia, tipo));
        } catch (DataAccessException e) {
            throw sinRedis(e);
        } catch (JsonProcessingException e) {
            log.warn("La copia de {} no se puede leer; decide PostgreSQL", clave);
            return Optional.empty();
        }
    }

    public void borrarObligatorio(List<String> claves) {
        try {
            redis.delete(claves);
        } catch (DataAccessException e) {
            throw sinRedis(e);
        }
    }

    public void borrarSiSePuede(List<String> claves) {
        try {
            redis.delete(claves);
        } catch (DataAccessException e) {
            log.warn("No se pudo borrar {} de Redis: {}", claves, e.getMessage());
        }
    }

    private static PiezaNoDisponibleException sinRedis(DataAccessException e) {
        return new PiezaNoDisponibleException("redis",
                "Redis no está disponible; el pago no se registró", e);
    }

    public void guardar(String clave, Duration ttl, Object datos) {
        try {
            redis.opsForValue().set(clave, json.writeValueAsString(datos), ttl);
        } catch (DataAccessException | JsonProcessingException e) {
            log.warn("No se pudo guardar {} en Redis: {}", clave, e.getMessage());
        }
    }
}
