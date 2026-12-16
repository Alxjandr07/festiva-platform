package ec.festiva.identity.cache;

import io.lettuce.core.ClientOptions.DisconnectedBehavior;
import org.springframework.boot.autoconfigure.data.redis.LettuceClientOptionsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RedisConfig {

    /** Si Redis está desconectado, falla enseguida en lugar de poner los comandos en espera. */
    @Bean
    LettuceClientOptionsBuilderCustomizer fallarSiNoHayConexion() {
        return opciones -> opciones.disconnectedBehavior(DisconnectedBehavior.REJECT_COMMANDS);
    }
}
