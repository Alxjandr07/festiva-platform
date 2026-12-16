package ec.festiva.payment.estadocuenta;

import ec.festiva.payment.factura.FacturaRespuesta;
import ec.festiva.payment.factura.SaldoRespuesta;
import java.util.List;

/** Cliente, facturas y saldo en una sola respuesta, con el origen de cada parte. */
public record EstadoCuentaRespuesta(
        DatosCliente cliente,
        List<FacturaRespuesta> facturas,
        SaldoRespuesta saldo,
        Origenes origenes) {

    /** Cada valor es HIT o MISS. */
    public record Origenes(String cliente, String facturas, String saldo) {
    }
}
