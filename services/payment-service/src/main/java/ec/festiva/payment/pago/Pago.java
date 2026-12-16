package ec.festiva.payment.pago;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.UUID;

/** Fila de la tabla pago. */
@Entity
public class Pago {

    @Id
    private UUID id;
    private UUID facturaId;
    private long montoCentavos;
    @Enumerated(EnumType.STRING)
    private MetodoPago metodo;
    private String claveIdempotencia;
    private Instant pagadoEn;

    protected Pago() {
        // lo necesita JPA
    }

    public UUID getId() {
        return id;
    }

    public UUID getFacturaId() {
        return facturaId;
    }

    public long getMontoCentavos() {
        return montoCentavos;
    }

    public MetodoPago getMetodo() {
        return metodo;
    }

    public String getClaveIdempotencia() {
        return claveIdempotencia;
    }

    public Instant getPagadoEn() {
        return pagadoEn;
    }
}
