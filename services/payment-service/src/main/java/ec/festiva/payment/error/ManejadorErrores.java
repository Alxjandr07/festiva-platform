package ec.festiva.payment.error;

import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Convierte las excepciones en respuestas claras, sin mostrar detalles internos. */
@RestControllerAdvice
public class ManejadorErrores extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    @ExceptionHandler
    ResponseEntity<Object> regla(ReglaException e) {
        return error(e.getEstado(), e.getCodigo(), e.getMessage(), null);
    }

    @ExceptionHandler
    ResponseEntity<Object> piezaApagada(PiezaNoDisponibleException e) {
        log.warn("{} no responde: {}", e.getPieza(), e.getMessage());
        return error(HttpStatus.SERVICE_UNAVAILABLE, "PIEZA_NO_DISPONIBLE", e.getMessage(), e.getPieza());
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ResponseEntity<Object> base(Exception e) {
        if (esFallaDeConexion(e)) {
            log.warn("PostgreSQL no responde: {}", e.getMessage());
            return error(HttpStatus.SERVICE_UNAVAILABLE, "PIEZA_NO_DISPONIBLE",
                    "La base de datos no está disponible", "postgres");
        }
        return inesperado(e);
    }

    @ExceptionHandler
    ResponseEntity<Object> inesperado(Exception e) {
        log.error("Error inesperado", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO", "Ocurrió un error inesperado", null);
    }

    /** Errores que detecta Spring: id que no es UUID, parámetro muy largo, ruta que no existe, etc. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object cuerpo,
            HttpHeaders cabeceras, HttpStatusCode estado, WebRequest solicitud) {
        if (e instanceof MissingRequestHeaderException falta) {
            return error(estado, "FALTA_CABECERA", "Falta la cabecera " + falta.getHeaderName(), null);
        }
        return switch (estado.value()) {
            case 404 -> error(estado, "RUTA_NO_ENCONTRADA", "La ruta no existe", null);
            case 405 -> error(estado, "METODO_NO_PERMITIDO", "La ruta no admite ese método", null);
            default -> estado.is4xxClientError()
                    ? error(estado, "SOLICITUD_INCORRECTA", "La solicitud tiene datos inválidos", null)
                    : inesperado(e);
        };
    }

    /** Busca en las causas un error de conexión (SQLState 08) o de base apagándose (57P). */
    private static boolean esFallaDeConexion(Throwable e) {
        for (Throwable causa = e; causa != null; causa = causa.getCause()) {
            if (causa instanceof java.sql.SQLTransientConnectionException) {
                return true;
            }
            if (causa instanceof SQLException sql && sql.getSQLState() != null
                    && (sql.getSQLState().startsWith("08") || sql.getSQLState().startsWith("57P"))) {
                return true;
            }
        }
        return false;
    }

    private static ResponseEntity<Object> error(HttpStatusCode estado, String codigo, String mensaje, String pieza) {
        return ResponseEntity.status(estado).body(new ErrorRespuesta(codigo, mensaje, pieza));
    }
}
