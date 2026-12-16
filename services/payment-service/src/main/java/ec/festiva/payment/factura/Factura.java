package ec.festiva.payment.factura;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Fila de la tabla factura. clienteId es solo una referencia: el cliente está en identity-service. */
@Entity
public class Factura {

    @Id
    private UUID id;
    private UUID clienteId;
    private String numero;
    private String concepto;
    private long totalCentavos;
    @JdbcTypeCode(SqlTypes.CHAR)
    private String moneda;
    @Enumerated(EnumType.STRING)
    private EstadoFactura estado;
    private LocalDate emitidaEn;
    private LocalDate venceEn;

    protected Factura() {
        // lo necesita JPA
    }

    public UUID getId() {
        return id;
    }

    public UUID getClienteId() {
        return clienteId;
    }

    public String getNumero() {
        return numero;
    }

    public String getConcepto() {
        return concepto;
    }

    public long getTotalCentavos() {
        return totalCentavos;
    }

    public String getMoneda() {
        return moneda;
    }

    public EstadoFactura getEstado() {
        return estado;
    }

    public LocalDate getEmitidaEn() {
        return emitidaEn;
    }

    public LocalDate getVenceEn() {
        return venceEn;
    }
}
