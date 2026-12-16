package ec.festiva.payment.factura;

/** Resultado de la consulta que trae la factura junto con la suma de sus pagos. */
public interface FacturaConPagado {

    Factura getFactura();

    long getPagadoCentavos();
}
