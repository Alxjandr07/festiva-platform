package ec.festiva.payment.estadocuenta;

import java.util.UUID;

/** Datos del cliente tal como los entrega identity-service. Aquí no se guardan. */
public record DatosCliente(
        UUID id,
        String nombres,
        String apellidos,
        String correo,
        String telefono,
        String ciudad,
        String estado) {
}
