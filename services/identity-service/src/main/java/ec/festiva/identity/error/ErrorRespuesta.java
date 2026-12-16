package ec.festiva.identity.error;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Cuerpo de todos los errores. "pieza" solo aparece cuando algo está apagado (503). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorRespuesta(String codigo, String mensaje, String pieza) {
}
