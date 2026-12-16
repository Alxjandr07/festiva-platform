package ec.festiva.payment.cache;

import java.util.Locale;
import java.util.function.Supplier;
import org.springframework.http.ResponseEntity;

/** Agrega el origen del dato (HIT = Redis, MISS = PostgreSQL) y cuánto tardó en obtenerse. */
public final class RespuestaConCache {

    private RespuestaConCache() {
    }

    public static <T> ResponseEntity<T> de(Supplier<Resultado<T>> consulta) {
        long inicio = System.nanoTime();
        Resultado<T> resultado = consulta.get();
        double ms = (System.nanoTime() - inicio) / 1_000_000.0;
        return ResponseEntity.ok()
                .header("X-Cache", resultado.desdeCache() ? "HIT" : "MISS")
                .header("X-Tiempo-Ms", String.format(Locale.ROOT, "%.2f", ms))
                .body(resultado.datos());
    }
}
