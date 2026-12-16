package ec.festiva.payment.factura;

import ec.festiva.payment.error.ReglaException;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.http.HttpStatus;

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

    /** Comprueba que el pago se pueda hacer y cambia el estado. Debe llamarse con la factura bloqueada. */
    public void aplicarPago(long pagadoAntes, long monto) {
        if (estado == EstadoFactura.ANULADA) {
            throw rechazo("FACTURA_ANULADA", "La factura está anulada y no admite pagos");
        }
        long saldo = totalCentavos - pagadoAntes;
        if (saldo <= 0) {
            throw rechazo("FACTURA_PAGADA", "La factura ya está pagada");
        }
        if (monto > saldo) {
            throw rechazo("SUPERA_SALDO", "El pago supera el saldo de la factura (" + saldo + " centavos)");
        }
        estado = monto == saldo ? EstadoFactura.PAGADA : EstadoFactura.PAGADA_PARCIAL;
    }

    private static ReglaException rechazo(String codigo, String mensaje) {
        return new ReglaException(HttpStatus.UNPROCESSABLE_ENTITY, codigo, mensaje);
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
