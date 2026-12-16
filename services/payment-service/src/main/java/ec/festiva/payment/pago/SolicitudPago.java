package ec.festiva.payment.pago;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record SolicitudPago(
        @NotNull UUID facturaId,
        @NotNull @Positive Long montoCentavos,
        @NotNull MetodoPago metodo) {
}
