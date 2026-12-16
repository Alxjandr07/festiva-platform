package ec.festiva.identity.cliente;

import java.util.UUID;

/** Lo que se devuelve por HTTP y lo que se guarda en Redis. */
public record ClienteRespuesta(
        UUID id,
        String nombres,
        String apellidos,
        String correo,
        String telefono,
        String ciudad,
        EstadoCliente estado) {

    static ClienteRespuesta de(Cliente c) {
        return new ClienteRespuesta(c.getId(), c.getNombres(), c.getApellidos(), c.getCorreo(),
                c.getTelefono(), c.getCiudad(), c.getEstado());
    }
}
