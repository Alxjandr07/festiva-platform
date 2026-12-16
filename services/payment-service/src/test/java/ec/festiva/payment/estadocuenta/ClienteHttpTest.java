package ec.festiva.payment.estadocuenta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import ec.festiva.payment.error.PiezaNoDisponibleException;
import ec.festiva.payment.error.ReglaException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/** Simula a identity-service con un servidor pequeño para ver cada forma de responder o fallar. */
class ClienteHttpTest {

    private static final UUID ID = UUID.fromString("c0000000-0000-4000-8000-000000000001");

    private HttpServer servidor;
    private ClienteHttp clientes;

    @BeforeEach
    void encender() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        servidor.start();
        clientes = new ClienteHttp(RestClient.builder(), "http://127.0.0.1:" + servidor.getAddress().getPort());
    }

    @AfterEach
    void apagar() {
        servidor.stop(0);
    }

    @Test
    void devuelveElClienteYSuOrigen() {
        responder(200, "{\"id\":\"" + ID + "\",\"nombres\":\"María\",\"ciudad\":\"Guayaquil\"}", 0);

        var resultado = clientes.buscar(ID);

        assertThat(resultado.datos().nombres()).isEqualTo("María");
        assertThat(resultado.desdeCache()).isTrue();
    }

    @Test
    void conservaElNoEncontrado() {
        responder(404, "{}", 0);

        assertThatThrownBy(() -> clientes.buscar(ID)).isInstanceOfSatisfying(ReglaException.class,
                e -> assertThat(e.getEstado().value()).isEqualTo(404));
    }

    @Test
    void conservaLaPiezaQueLeFaltaAIdentity() {
        responder(503, "{\"codigo\":\"X\",\"mensaje\":\"Sin base\",\"pieza\":\"postgres\"}", 0);

        fallaPor("postgres");
    }

    @Test
    void identityApagadoNombraAIdentity() {
        servidor.stop(0);

        fallaPor("identity-service");
    }

    @Test
    void identityQueNoContestaNoHaceEsperarSinLimite() {
        responder(200, "{}", 10_000);
        long inicio = System.nanoTime();

        fallaPor("identity-service");

        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(5));
    }

    private void fallaPor(String pieza) {
        assertThatThrownBy(() -> clientes.buscar(ID)).isInstanceOfSatisfying(PiezaNoDisponibleException.class,
                e -> assertThat(e.getPieza()).isEqualTo(pieza));
    }

    private void responder(int estado, String cuerpo, long esperaMs) {
        servidor.createContext("/api/v1/clientes/" + ID, intercambio -> {
            try {
                Thread.sleep(esperaMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.getResponseHeaders().add("X-Cache", "HIT");
            intercambio.sendResponseHeaders(estado, bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
    }
}
