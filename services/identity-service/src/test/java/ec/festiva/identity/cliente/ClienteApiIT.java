package ec.festiva.identity.cliente;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Prueba la API con un PostgreSQL y un Redis reales, creados solo para la prueba. */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ClienteApiIT {

    private static final String RUTA = "/api/v1/clientes";
    private static final String ID = "c0000000-0000-4000-8000-000000000001";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");

    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7").withExposedPorts(6379);

    @Autowired
    TestRestTemplate http;
    @Autowired
    StringRedisTemplate redis;

    @BeforeEach
    void vaciarCache() {
        redis.execute((org.springframework.data.redis.core.RedisCallback<Void>) c -> {
            c.serverCommands().flushDb();
            return null;
        });
    }

    @Test
    void laPrimeraConsultaVieneDeLaBaseYLaSegundaDeRedis() {
        var primera = get(RUTA + "/" + ID);
        var segunda = get(RUTA + "/" + ID);

        assertThat(primera.getHeaders().getFirst("X-Cache")).isEqualTo("MISS");
        assertThat(segunda.getHeaders().getFirst("X-Cache")).isEqualTo("HIT");
        assertThat(segunda.getHeaders().getFirst("X-Tiempo-Ms")).isNotNull();
        assertThat(segunda.getBody()).isEqualTo(primera.getBody());
        assertThat(redis.getExpire("cache:cliente:" + ID)).isBetween(1L, 600L);
    }

    @Test
    void sinFiltroListaTodosLosClientes() {
        assertThat(get(RUTA).getBody()).hasSize(10);
    }

    @Test
    void laCiudadIgnoraMayusculasYEspacios() {
        var normal = get(RUTA + "?ciudad=Guayaquil");
        var rara = get(RUTA + "?ciudad=  gUAYAQUIL ");

        assertThat(normal.getBody()).hasSize(3)
                .allMatch(c -> c.get("ciudad").asText().equals("Guayaquil"));
        assertThat(rara.getBody()).isEqualTo(normal.getBody());
        assertThat(rara.getHeaders().getFirst("X-Cache")).isEqualTo("HIT");
    }

    @Test
    void unaCiudadSinClientesDevuelveListaVaciaYNoAfectaLaListaCompleta() {
        var vacia = get(RUTA + "?ciudad=_todas");

        assertThat(vacia.getStatusCode().value()).isEqualTo(200);
        assertThat(vacia.getBody()).isEmpty();
        assertThat(get(RUTA).getBody()).hasSize(10);
    }

    @Test
    void unClienteQueNoExisteDa404YNoSeGuardaEnCache() {
        String otro = "c0000000-0000-4000-8000-999999999999";
        var respuesta = get(RUTA + "/" + otro);

        assertThat(respuesta.getStatusCode().value()).isEqualTo(404);
        assertThat(respuesta.getBody().get("codigo").asText()).isEqualTo("CLIENTE_NO_ENCONTRADO");
        assertThat(redis.hasKey("cache:cliente:" + otro)).isFalse();
    }

    @Test
    void losDatosInvalidosDan400() {
        assertThat(get(RUTA + "/abc").getStatusCode().value()).isEqualTo(400);
        assertThat(get(RUTA + "?ciudad=" + "a".repeat(61)).getStatusCode().value()).isEqualTo(400);
    }

    private ResponseEntity<JsonNode> get(String ruta) {
        return http.getForEntity(ruta, JsonNode.class);
    }
}
