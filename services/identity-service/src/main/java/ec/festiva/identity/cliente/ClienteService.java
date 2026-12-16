package ec.festiva.identity.cliente;

import com.fasterxml.jackson.core.type.TypeReference;
import ec.festiva.identity.cache.CacheRedis;
import ec.festiva.identity.cache.Resultado;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ClienteService {

    private static final Duration TTL_LISTA = Duration.ofMinutes(2);
    private static final Duration TTL_CLIENTE = Duration.ofMinutes(10);

    /** En mayúsculas, para que nunca coincida con una ciudad escrita por el usuario. */
    private static final String TODAS = "_TODAS";

    private final ClienteRepository repositorio;
    private final CacheRedis cache;

    public ClienteService(ClienteRepository repositorio, CacheRedis cache) {
        this.repositorio = repositorio;
        this.cache = cache;
    }

    public Resultado<List<ClienteRespuesta>> listar(String ciudad) {
        String filtro = ciudad == null ? "" : ciudad.strip().toLowerCase(Locale.ROOT);
        String clave = "cache:clientes:" + (filtro.isEmpty() ? TODAS : filtro);

        return cache.obtener(clave, TTL_LISTA, new TypeReference<>() { }, () -> {
            List<Cliente> clientes = filtro.isEmpty()
                    ? repositorio.findAllByOrderByApellidosAscNombresAsc()
                    : repositorio.buscarPorCiudad(filtro);
            return clientes.stream().map(ClienteRespuesta::de).toList();
        });
    }

    public Resultado<ClienteRespuesta> buscar(UUID id) {
        return cache.obtener("cache:cliente:" + id, TTL_CLIENTE, new TypeReference<>() { },
                () -> repositorio.findById(id)
                        .map(ClienteRespuesta::de)
                        .orElseThrow(() -> new ClienteNoEncontradoException(id)));
    }
}
