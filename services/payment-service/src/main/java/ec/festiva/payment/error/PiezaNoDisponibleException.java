package ec.festiva.payment.error;

/** Una pieza que hace falta está apagada o no responde. Se devuelve como 503. */
public class PiezaNoDisponibleException extends RuntimeException {

    private final String pieza;

    public PiezaNoDisponibleException(String pieza, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.pieza = pieza;
    }

    public String getPieza() {
        return pieza;
    }
}
