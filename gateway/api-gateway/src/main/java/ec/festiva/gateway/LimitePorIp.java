package ec.festiva.gateway;

import java.util.Objects;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/** El límite de peticiones se cuenta por separado para cada dirección IP. */
@Component
public class LimitePorIp implements KeyResolver {

    @Override
    public Mono<String> resolve(ServerWebExchange solicitud) {
        var origen = Objects.requireNonNull(solicitud.getRequest().getRemoteAddress());
        return Mono.just(origen.getAddress().getHostAddress());
    }
}
