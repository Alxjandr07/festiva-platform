package ec.festiva.payment.estadocuenta;

import ec.festiva.payment.cache.Resultado;
import ec.festiva.payment.estadocuenta.EstadoCuentaRespuesta.Origenes;
import ec.festiva.payment.factura.FacturaService;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class EstadoCuentaService {

    private final ClienteHttp clientes;
    private final FacturaService facturas;

    public EstadoCuentaService(ClienteHttp clientes, FacturaService facturas) {
        this.clientes = clientes;
        this.facturas = facturas;
    }

    public Resultado<EstadoCuentaRespuesta> consultar(UUID clienteId) {
        var cliente = clientes.buscar(clienteId);   // primero: si falla, no hay nada más que consultar
        var lista = facturas.facturas(clienteId);
        var saldo = facturas.saldo(clienteId);

        var respuesta = new EstadoCuentaRespuesta(cliente.datos(), lista.datos(), saldo.datos(),
                new Origenes(origen(cliente), origen(lista), origen(saldo)));
        return new Resultado<>(respuesta, cliente.desdeCache() && lista.desdeCache() && saldo.desdeCache());
    }

    private static String origen(Resultado<?> resultado) {
        return resultado.desdeCache() ? "HIT" : "MISS";
    }
}
