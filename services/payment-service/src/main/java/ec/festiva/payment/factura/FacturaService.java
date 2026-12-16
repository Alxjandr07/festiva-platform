package ec.festiva.payment.factura;

import com.fasterxml.jackson.core.type.TypeReference;
import ec.festiva.payment.cache.CacheRedis;
import ec.festiva.payment.cache.Resultado;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class FacturaService {

    private static final Duration TTL_FACTURAS = Duration.ofMinutes(5);
    private static final Duration TTL_SALDO = Duration.ofMinutes(1);

    private final FacturaRepository repositorio;
    private final CacheRedis cache;

    public FacturaService(FacturaRepository repositorio, CacheRedis cache) {
        this.repositorio = repositorio;
        this.cache = cache;
    }

    public static String claveFacturas(UUID clienteId) {
        return "cache:facturas:" + clienteId;
    }

    public static String claveSaldo(UUID clienteId) {
        return "cache:saldo:" + clienteId;
    }

    public Resultado<List<FacturaRespuesta>> facturas(UUID clienteId) {
        return cache.obtener(claveFacturas(clienteId), TTL_FACTURAS, new TypeReference<>() { },
                () -> leerFacturas(clienteId));
    }

    public Resultado<SaldoRespuesta> saldo(UUID clienteId) {
        return cache.obtener(claveSaldo(clienteId), TTL_SALDO, new TypeReference<>() { },
                () -> SaldoRespuesta.calcular(clienteId, leerFacturas(clienteId)));
    }

    private List<FacturaRespuesta> leerFacturas(UUID clienteId) {
        return repositorio.buscarPorCliente(clienteId).stream().map(FacturaRespuesta::de).toList();
    }
}
