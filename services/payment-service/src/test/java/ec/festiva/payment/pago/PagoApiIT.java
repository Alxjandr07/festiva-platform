package ec.festiva.payment.pago;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Pagos contra PostgreSQL y Redis reales. Cada prueba usa una factura distinta de los datos de prueba. */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PagoApiIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");

    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7").withExposedPorts(6379);

    @Autowired
    TestRestTemplate http;
    @Autowired
    JdbcTemplate sql;

    @Test
    void elPagoBorraLaCacheYElSaldoSiguienteEsElNuevo() {
        String saldo = "/api/v1/clientes/c0000000-0000-4000-8000-000000000001/saldo";
        http.getForEntity(saldo, JsonNode.class);
        var antes = http.getForEntity(saldo, JsonNode.class);

        assertThat(pagar(1, "cache-1", "20000").getStatusCode().value()).isEqualTo(201);
        var despues = http.getForEntity(saldo, JsonNode.class);

        assertThat(antes.getHeaders().getFirst("X-Cache")).isEqualTo("HIT");
        assertThat(antes.getBody().get("saldoCentavos").asLong()).isEqualTo(60_000);
        assertThat(despues.getHeaders().getFirst("X-Cache")).isEqualTo("MISS");
        assertThat(despues.getBody().get("saldoCentavos").asLong()).isEqualTo(40_000);
    }

    @Test
    void diezVecesLaMismaClaveALaVezRegistraUnSoloPago() throws Exception {
        var respuestas = aLaVez(10, i -> pagar(3, "doble-clic", "1000"));

        assertThat(respuestas).filteredOn(r -> r.getStatusCode().value() == 201).hasSize(1);
        assertThat(respuestas).filteredOn(r -> r.getStatusCode().value() == 200).hasSize(9);
        assertThat(respuestas).extracting(r -> r.getBody().get("id").asText())
                .containsOnly(respuestas.getFirst().getBody().get("id").asText());
        assertThat(pagado(3)).isEqualTo(1000);
    }

    @Test
    void laMismaClaveConOtrosDatosSeRechaza() {
        pagar(5, "reutilizada", "100");
        var otra = pagar(5, "reutilizada", "200");

        assertThat(otra.getStatusCode().value()).isEqualTo(409);
        assertThat(pagado(5)).isEqualTo(100);
    }

    @Test
    void pagosSimultaneosNuncaSuperanElSaldo() throws Exception {
        // La factura 10 debe 62000: de ocho pagos de 20000 solo caben tres
        var respuestas = aLaVez(8, i -> pagar(10, "simultaneo-" + i, "20000"));

        assertThat(pagado(10)).isEqualTo(60_000);
        assertThat(respuestas).filteredOn(r -> r.getStatusCode().value() == 201).hasSize(3);
        assertThat(respuestas).filteredOn(r -> r.getStatusCode().value() == 422).hasSize(5);
    }

    @Test
    void losDatosInvalidosDan400YNoRegistranNada() {
        assertThat(pagar(14, "cero", "0").getStatusCode().value()).isEqualTo(400);
        assertThat(pagar(14, "negativo", "-5").getStatusCode().value()).isEqualTo(400);
        assertThat(pagar(14, "decimal", "10.5").getStatusCode().value()).isEqualTo(400);
        assertThat(pagar(14, "x".repeat(65), "100").getStatusCode().value()).isEqualTo(400);
        assertThat(pagar(14, null, "100").getBody().get("codigo").asText()).isEqualTo("FALTA_CABECERA");
        assertThat(pagado(14)).isZero();
    }

    @Test
    void unaFacturaQueNoExisteDa404() {
        assertThat(pagar(999, "sin-factura", "100").getStatusCode().value()).isEqualTo(404);
    }

    private ResponseEntity<JsonNode> pagar(int factura, String clave, String monto) {
        var cabeceras = new HttpHeaders();
        cabeceras.setContentType(MediaType.APPLICATION_JSON);
        if (clave != null) {
            cabeceras.set("Idempotency-Key", clave);
        }
        String cuerpo = "{\"facturaId\":\"%s\",\"montoCentavos\":%s,\"metodo\":\"TARJETA\"}"
                .formatted(idFactura(factura), monto);
        return http.postForEntity("/api/v1/pagos", new HttpEntity<>(cuerpo, cabeceras), JsonNode.class);
    }

    private long pagado(int factura) {
        return sql.queryForObject("select coalesce(sum(monto_centavos), 0) from pago where factura_id = ?::uuid",
                Long.class, idFactura(factura));
    }

    private static String idFactura(int n) {
        return "f0000000-0000-4000-8000-%012d".formatted(n);
    }

    private static <T> List<T> aLaVez(int veces, IntFunction<T> accion) throws Exception {
        try (var hilos = Executors.newFixedThreadPool(veces)) {
            var tareas = new ArrayList<Callable<T>>();
            for (int i = 0; i < veces; i++) {
                int n = i;
                tareas.add(() -> accion.apply(n));
            }
            var respuestas = new ArrayList<T>();
            for (var futuro : hilos.invokeAll(tareas)) {
                respuestas.add(futuro.get());
            }
            return respuestas;
        }
    }
}
