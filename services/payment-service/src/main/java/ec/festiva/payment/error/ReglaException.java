package ec.festiva.payment.error;

import org.springframework.http.HttpStatus;

/** La solicitud se entiende, pero una regla de Festiva no permite cumplirla (404, 409 o 422). */
public class ReglaException extends RuntimeException {

    private final HttpStatus estado;
    private final String codigo;

    public ReglaException(HttpStatus estado, String codigo, String mensaje) {
        super(mensaje);
        this.estado = estado;
        this.codigo = codigo;
    }

    public HttpStatus getEstado() {
        return estado;
    }

    public String getCodigo() {
        return codigo;
    }
}
