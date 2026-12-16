package ec.festiva.payment.pago;

import java.time.Instant;
import java.util.UUID;

public record PagoRespuesta(UUID id, UUID facturaId, long montoCentavos, MetodoPago metodo, Instant pagadoEn) {

    static PagoRespuesta de(Pago p) {
        return new PagoRespuesta(p.getId(), p.getFacturaId(), p.getMontoCentavos(), p.getMetodo(), p.getPagadoEn());
    }

    boolean correspondeA(SolicitudPago s) {
        return facturaId.equals(s.facturaId()) && montoCentavos == s.montoCentavos() && metodo == s.metodo();
    }
}
