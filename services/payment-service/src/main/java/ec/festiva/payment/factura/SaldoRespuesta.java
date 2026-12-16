package ec.festiva.payment.factura;

import java.util.List;
import java.util.UUID;

/** Totales de un cliente, en centavos. Las facturas anuladas no cuentan. */
public record SaldoRespuesta(
        UUID clienteId,
        long facturadoCentavos,
        long pagadoCentavos,
        long saldoCentavos,
        String moneda) {

    static SaldoRespuesta calcular(UUID clienteId, List<FacturaRespuesta> facturas) {
        long facturado = 0;
        long pagado = 0;
        for (FacturaRespuesta f : facturas) {
            if (f.estado() != EstadoFactura.ANULADA) {
                facturado += f.totalCentavos();
                pagado += f.pagadoCentavos();
            }
        }
        return new SaldoRespuesta(clienteId, facturado, pagado, facturado - pagado, "USD");
    }
}
