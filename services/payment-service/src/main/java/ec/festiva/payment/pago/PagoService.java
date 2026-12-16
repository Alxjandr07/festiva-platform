package ec.festiva.payment.pago;

import ec.festiva.payment.cache.CacheRedis;
import ec.festiva.payment.error.ReglaException;
import ec.festiva.payment.factura.Factura;
import ec.festiva.payment.factura.FacturaRepository;
import ec.festiva.payment.factura.FacturaService;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PagoService {

    private static final Duration TTL_IDEMPOTENCIA = Duration.ofHours(24);

    private final FacturaRepository facturas;
    private final PagoRepository pagos;
    private final CacheRedis cache;
    private final TransactionTemplate transaccion;

    public PagoService(FacturaRepository facturas, PagoRepository pagos, CacheRedis cache,
            TransactionTemplate transaccion) {
        this.facturas = facturas;
        this.pagos = pagos;
        this.cache = cache;
        this.transaccion = transaccion;
    }

    /** repetido = la clave ya se había usado para este mismo pago, así que no se cobró otra vez. */
    public record PagoRegistrado(PagoRespuesta pago, boolean repetido) {
    }

    private record Guardado(PagoRegistrado resultado, UUID clienteId) {
    }

    public PagoRegistrado registrar(String clave, SolicitudPago solicitud) {
        // 1. ¿Redis ya conoce esta clave? Si Redis está apagado, el pago se rechaza aquí (503).
        String claveRedis = "idem:" + clave;
        Optional<PagoRespuesta> conocido = cache.leerObligatorio(claveRedis, PagoRespuesta.class);
        if (conocido.isPresent()) {
            return repetido(conocido.get(), solicitud);
        }

        // 2 a 5. Todo o nada: si algo falla, PostgreSQL deshace el pago completo.
        Guardado guardado;
        try {
            guardado = transaccion.execute(estado -> guardar(clave, solicitud));
        } catch (DataIntegrityViolationException e) {
            // otra factura usó la misma clave al mismo tiempo
            throw claveReutilizada();
        }

        // 6. Ya confirmado: se borra otra vez, por si alguien guardó el saldo viejo mientras tanto.
        cache.borrarSiSePuede(clavesDe(guardado.clienteId()));
        cache.guardar(claveRedis, TTL_IDEMPOTENCIA, guardado.resultado().pago());
        return guardado.resultado();
    }

    private Guardado guardar(String clave, SolicitudPago solicitud) {
        // 2. Bloquear la factura: otro pago de la misma factura espera aquí hasta que este termine.
        Factura factura = facturas.bloquear(solicitud.facturaId())
                .orElseThrow(() -> new ReglaException(HttpStatus.NOT_FOUND, "FACTURA_NO_ENCONTRADA",
                        "No existe una factura con id " + solicitud.facturaId()));

        // 3. PostgreSQL es quien garantiza que la clave no se repita.
        Optional<Pago> previo = pagos.findByClaveIdempotencia(clave);
        if (previo.isPresent()) {
            return new Guardado(repetido(PagoRespuesta.de(previo.get()), solicitud), factura.getClienteId());
        }

        // 4. Validar el saldo, guardar el pago y actualizar el estado de la factura.
        factura.aplicarPago(pagos.sumarPorFactura(factura.getId()), solicitud.montoCentavos());
        Pago pago = pagos.saveAndFlush(
                new Pago(factura.getId(), solicitud.montoCentavos(), solicitud.metodo(), clave));

        // 5. Borrar la caché del cliente. Si Redis falla, la excepción deshace el pago.
        cache.borrarObligatorio(clavesDe(factura.getClienteId()));
        return new Guardado(new PagoRegistrado(PagoRespuesta.de(pago), false), factura.getClienteId());
    }

    private static List<String> clavesDe(UUID clienteId) {
        return List.of(FacturaService.claveFacturas(clienteId), FacturaService.claveSaldo(clienteId));
    }

    private static PagoRegistrado repetido(PagoRespuesta original, SolicitudPago solicitud) {
        if (!original.correspondeA(solicitud)) {
            throw claveReutilizada();
        }
        return new PagoRegistrado(original, true);
    }

    private static ReglaException claveReutilizada() {
        return new ReglaException(HttpStatus.CONFLICT, "CLAVE_REUTILIZADA",
                "La Idempotency-Key ya se usó con otros datos de pago");
    }
}
