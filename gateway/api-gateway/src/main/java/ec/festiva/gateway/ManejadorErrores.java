package ec.festiva.gateway;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/** Si el servicio de destino está apagado o no contesta, responde 503 y dice cuál es. */
@Component
@Order(-2)   // antes que el manejador de Spring Boot
public class ManejadorErrores implements ErrorWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ErrorRespuesta(String codigo, String mensaje, String pieza) {
    }

    private final ObjectMapper json;

    public ManejadorErrores(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange solicitud, Throwable e) {
        if (solicitud.getResponse().isCommitted()) {
            return Mono.error(e);
        }
        if (e instanceof ResponseStatusException r && r.getStatusCode().is4xxClientError()) {
            return r.getStatusCode().value() == 404
                    ? responder(solicitud, HttpStatus.NOT_FOUND, "RUTA_NO_ENCONTRADA", "La ruta no existe", null)
                    : responder(solicitud, HttpStatus.valueOf(r.getStatusCode().value()),
                            "SOLICITUD_INCORRECTA", "La solicitud no es válida", null);
        }

        Route ruta = solicitud.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        if (ruta == null) {
            log.error("Error inesperado", e);
            return responder(solicitud, HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO",
                    "Ocurrió un error inesperado", null);
        }
        log.warn("{} no responde: {}", ruta.getId(), e.toString());
        String nombre = ruta.getId().equals("identity-service") ? "clientes" : "facturación";
        return responder(solicitud, HttpStatus.SERVICE_UNAVAILABLE, "PIEZA_NO_DISPONIBLE",
                "No hay comunicación con el microservicio de " + nombre, ruta.getId());
    }

    private Mono<Void> responder(ServerWebExchange solicitud, HttpStatus estado, String codigo, String mensaje,
            String pieza) {
        var respuesta = solicitud.getResponse();
        respuesta.setStatusCode(estado);
        respuesta.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        try {
            byte[] cuerpo = json.writeValueAsBytes(new ErrorRespuesta(codigo, mensaje, pieza));
            return respuesta.writeWith(Mono.just(respuesta.bufferFactory().wrap(cuerpo)));
        } catch (JsonProcessingException e) {
            return Mono.error(e);
        }
    }
}
