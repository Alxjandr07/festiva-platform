package ec.festiva.gateway;

import io.lettuce.core.ClientOptions.DisconnectedBehavior;
import java.time.Duration;
import org.springframework.boot.autoconfigure.data.redis.LettuceClientOptionsBuilderCustomizer;
import org.springframework.cloud.gateway.config.HttpClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConexionConfig {

    /** Si Redis está desconectado, falla enseguida; el límite deja pasar la solicitud. */
    @Bean
    LettuceClientOptionsBuilderCustomizer fallarSiNoHayConexion() {
        return opciones -> opciones.disconnectedBehavior(DisconnectedBehavior.REJECT_COMMANDS);
    }

    /**
     * Un contenedor apagado pierde su nombre, y al volver puede tener otra IP.
     * Por eso se espera poco al buscar el nombre y se recuerda solo 5 segundos.
     */
    @Bean
    HttpClientCustomizer buscarNombresRapido() {
        return cliente -> cliente.resolver(nombres -> nombres
                .queryTimeout(Duration.ofSeconds(1))
                .cacheMaxTimeToLive(Duration.ofSeconds(5)));
    }
}
