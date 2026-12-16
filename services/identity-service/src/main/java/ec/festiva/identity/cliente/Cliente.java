package ec.festiva.identity.cliente;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.util.UUID;

/** Fila de la tabla cliente. Este apartado solo la consulta, por eso no tiene setters. */
@Entity
public class Cliente {

    @Id
    private UUID id;
    private String nombres;
    private String apellidos;
    private String correo;
    private String telefono;
    private String ciudad;
    @Enumerated(EnumType.STRING)
    private EstadoCliente estado;

    protected Cliente() {
        // lo necesita JPA
    }

    public UUID getId() {
        return id;
    }

    public String getNombres() {
        return nombres;
    }

    public String getApellidos() {
        return apellidos;
    }

    public String getCorreo() {
        return correo;
    }

    public String getTelefono() {
        return telefono;
    }

    public String getCiudad() {
        return ciudad;
    }

    public EstadoCliente getEstado() {
        return estado;
    }
}
