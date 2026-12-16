package ec.festiva.identity.cliente;

import ec.festiva.identity.cache.Resultado;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clientes")
public class ClienteController {

    private final ClienteService servicio;

    public ClienteController(ClienteService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public ResponseEntity<List<ClienteRespuesta>> listar(
            @RequestParam(required = false) @Size(max = 60) String ciudad) {
        return responder(() -> servicio.listar(ciudad));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ClienteRespuesta> buscar(@PathVariable UUID id) {
        return responder(() -> servicio.buscar(id));
    }

    /** Agrega el origen del dato (HIT = Redis, MISS = PostgreSQL) y cuánto tardó en obtenerse. */
    private static <T> ResponseEntity<T> responder(Supplier<Resultado<T>> consulta) {
        long inicio = System.nanoTime();
        Resultado<T> resultado = consulta.get();
        double ms = (System.nanoTime() - inicio) / 1_000_000.0;
        return ResponseEntity.ok()
                .header("X-Cache", resultado.desdeCache() ? "HIT" : "MISS")
                .header("X-Tiempo-Ms", String.format(Locale.ROOT, "%.2f", ms))
                .body(resultado.datos());
    }
}
