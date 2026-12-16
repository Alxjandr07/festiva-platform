package ec.festiva.payment.estadocuenta;

import ec.festiva.payment.cache.Resultado;
import ec.festiva.payment.error.ErrorRespuesta;
import ec.festiva.payment.error.PiezaNoDisponibleException;
import ec.festiva.payment.error.ReglaException;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse;
import org.springframework.web.client.RestClientException;

/**
 * Pide los datos del cliente a identity-service por HTTP, porque payment-service no puede leer su base.
 * Si identity-service está apagado, aquí es donde se nota.
 */
@Component
public class ClienteHttp {

    private static final Duration ESPERA_CONEXION = Duration.ofSeconds(1);
    private static final Duration ESPERA_RESPUESTA = Duration.ofSeconds(3);
    private static final String SIN_SERVICIO = "No hay comunicación con el microservicio de clientes";

    private final RestClient http;

    public ClienteHttp(RestClient.Builder builder, @Value("${festiva.identity-url}") String url) {
        var fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(ESPERA_CONEXION)
                .build());
        fabrica.setReadTimeout(ESPERA_RESPUESTA);
        this.http = builder.baseUrl(url).requestFactory(fabrica).build();
    }

    public Resultado<DatosCliente> buscar(UUID id) {
        try {
            return http.get().uri("/api/v1/clientes/{id}", id)
                    .exchange((solicitud, respuesta) -> interpretar(id, respuesta));
        } catch (RestClientException e) {
            throw new PiezaNoDisponibleException("identity-service", SIN_SERVICIO, e);
        }
    }

    private static Resultado<DatosCliente> interpretar(UUID id, ConvertibleClientHttpResponse respuesta)
            throws IOException {
        int estado = respuesta.getStatusCode().value();
        if (estado == 200) {
            boolean desdeCache = "HIT".equals(respuesta.getHeaders().getFirst("X-Cache"));
            return new Resultado<>(respuesta.bodyTo(DatosCliente.class), desdeCache);
        }
        if (estado == 404) {
            throw new ReglaException(HttpStatus.NOT_FOUND, "CLIENTE_NO_ENCONTRADO",
                    "No existe un cliente con id " + id);
        }
        if (estado == 503) {
            // identity-service sí contestó, pero le falta algo: se conserva qué pieza es
            ErrorRespuesta error = respuesta.bodyTo(ErrorRespuesta.class);
            if (error != null && error.pieza() != null) {
                throw new PiezaNoDisponibleException(error.pieza(), error.mensaje(), null);
            }
        }
        throw new PiezaNoDisponibleException("identity-service", SIN_SERVICIO, null);
    }
}
