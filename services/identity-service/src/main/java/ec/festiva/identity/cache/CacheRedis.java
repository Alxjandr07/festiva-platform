package ec.festiva.identity.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Caché de consultas: primero busca en Redis y, si no está, va a la base y guarda una copia.
 * Si Redis está apagado la consulta sigue funcionando, siempre desde la base.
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

    private void guardar(String clave, Duration ttl, Object datos) {
        try {
            redis.opsForValue().set(clave, json.writeValueAsString(datos), ttl);
        } catch (DataAccessException | JsonProcessingException e) {
            log.warn("No se pudo guardar {} en Redis: {}", clave, e.getMessage());
        }
    }
}
