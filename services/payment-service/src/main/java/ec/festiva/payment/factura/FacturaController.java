package ec.festiva.payment.factura;

import ec.festiva.payment.cache.RespuestaConCache;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clientes/{clienteId}")
public class FacturaController {

    private final FacturaService servicio;

    public FacturaController(FacturaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/facturas")
    public ResponseEntity<List<FacturaRespuesta>> facturas(@PathVariable UUID clienteId) {
        return RespuestaConCache.de(() -> servicio.facturas(clienteId));
    }

    @GetMapping("/saldo")
    public ResponseEntity<SaldoRespuesta> saldo(@PathVariable UUID clienteId) {
        return RespuestaConCache.de(() -> servicio.saldo(clienteId));
    }
}
