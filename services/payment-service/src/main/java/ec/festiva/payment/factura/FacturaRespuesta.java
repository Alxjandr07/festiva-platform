package ec.festiva.payment.factura;

import java.time.LocalDate;
import java.util.UUID;

/** Una factura con su saldo. Todos los montos van en centavos. */
public record FacturaRespuesta(
        UUID id,
        String numero,
        String concepto,
        long totalCentavos,
        long pagadoCentavos,
        long saldoCentavos,
        String moneda,
        EstadoFactura estado,
        LocalDate emitidaEn,
        LocalDate venceEn) {

    static FacturaRespuesta de(FacturaConPagado fila) {
        Factura f = fila.getFactura();
        long pagado = fila.getPagadoCentavos();
        return new FacturaRespuesta(f.getId(), f.getNumero(), f.getConcepto(), f.getTotalCentavos(),
                pagado, f.getTotalCentavos() - pagado, f.getMoneda(), f.getEstado(),
                f.getEmitidaEn(), f.getVenceEn());
    }
}
