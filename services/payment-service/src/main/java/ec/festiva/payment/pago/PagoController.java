package ec.festiva.payment.pago;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PagoController {

    private final PagoService servicio;

    public PagoController(PagoService servicio) {
        this.servicio = servicio;
    }

    /** 201 si se registró un pago nuevo; 200 si era una repetición y se devuelve el original. */
    @PostMapping("/api/v1/pagos")
    public ResponseEntity<PagoRespuesta> registrar(
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 64) String clave,
            @Valid @RequestBody SolicitudPago solicitud) {
        var registrado = servicio.registrar(clave, solicitud);
        return ResponseEntity.status(registrado.repetido() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(registrado.pago());
    }
}
