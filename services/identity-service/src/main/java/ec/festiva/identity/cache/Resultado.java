package ec.festiva.identity.cache;

/** Un dato y si vino de la caché (HIT) o de la base (MISS). */
public record Resultado<T>(T datos, boolean desdeCache) {
}
