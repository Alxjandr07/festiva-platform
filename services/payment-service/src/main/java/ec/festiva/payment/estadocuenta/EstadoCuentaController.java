package ec.festiva.payment.estadocuenta;

import ec.festiva.payment.cache.RespuestaConCache;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EstadoCuentaController {

    private final EstadoCuentaService servicio;

    public EstadoCuentaController(EstadoCuentaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/api/v1/clientes/{clienteId}/estado-cuenta")
    public ResponseEntity<EstadoCuentaRespuesta> consultar(@PathVariable UUID clienteId) {
        return RespuestaConCache.de(() -> servicio.consultar(clienteId));
    }
}
