package ec.festiva.payment.pago;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ec.festiva.payment.cache.CacheRedis;
import ec.festiva.payment.error.PiezaNoDisponibleException;
import ec.festiva.payment.error.ReglaException;
import ec.festiva.payment.factura.EstadoFactura;
import ec.festiva.payment.factura.Factura;
import ec.festiva.payment.factura.FacturaRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Reglas de pago, sin base ni Redis. */
class PagoServiceTest {

    private static final UUID FACTURA = UUID.randomUUID();

    private final FacturaRepository facturas = mock(FacturaRepository.class);
    private final PagoRepository pagos = mock(PagoRepository.class);
    private final CacheRedis cache = mock(CacheRedis.class);
    private final PlatformTransactionManager gestor = mock(PlatformTransactionManager.class);
    private final PagoService servicio = new PagoService(facturas, pagos, cache, new TransactionTemplate(gestor));

    @BeforeEach
    void sinPagosPrevios() {
        when(cache.leerObligatorio(any(), any())).thenReturn(Optional.empty());
        when(pagos.findByClaveIdempotencia(any())).thenReturn(Optional.empty());
        when(pagos.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void unPagoParcialDejaLaFacturaPagadaParcialmente() {
        Factura factura = factura(60_000, 0, EstadoFactura.EMITIDA);

        assertThat(pagar(20_000).repetido()).isFalse();
        assertThat(factura.getEstado()).isEqualTo(EstadoFactura.PAGADA_PARCIAL);
    }

    @Test
    void pagarTodoElSaldoDejaLaFacturaPagada() {
        Factura factura = factura(60_000, 20_000, EstadoFactura.PAGADA_PARCIAL);

        pagar(40_000);

        assertThat(factura.getEstado()).isEqualTo(EstadoFactura.PAGADA);
    }

    @Test
    void noSePuedePagarNiUnCentavoMasQueElSaldo() {
        factura(60_000, 20_000, EstadoFactura.PAGADA_PARCIAL);
        rechaza(40_001, "SUPERA_SALDO");
    }

    @Test
    void noSePuedePagarUnaFacturaAnulada() {
        factura(60_000, 0, EstadoFactura.ANULADA);
        rechaza(100, "FACTURA_ANULADA");
    }

    @Test
    void noSePuedePagarUnaFacturaYaPagada() {
        factura(60_000, 60_000, EstadoFactura.PAGADA);
        rechaza(100, "FACTURA_PAGADA");
    }

    @Test
    void siRedisFallaAlBorrarLaCacheSeDeshaceElPago() {
        factura(60_000, 0, EstadoFactura.EMITIDA);
        doThrow(new PiezaNoDisponibleException("redis", "apagado", null)).when(cache).borrarObligatorio(any());

        assertThatThrownBy(() -> pagar(100)).isInstanceOf(PiezaNoDisponibleException.class);
        verify(gestor).rollback(any());
        verify(gestor, never()).commit(any());
    }

    private void rechaza(long monto, String codigo) {
        assertThatThrownBy(() -> pagar(monto)).isInstanceOfSatisfying(ReglaException.class,
                e -> assertThat(e.getCodigo()).isEqualTo(codigo));
        verify(pagos, never()).saveAndFlush(any());
    }

    private PagoService.PagoRegistrado pagar(long monto) {
        return servicio.registrar("clave", new SolicitudPago(FACTURA, monto, MetodoPago.TARJETA));
    }

    private Factura factura(long total, long pagado, EstadoFactura estado) {
        Factura f = BeanUtils.instantiateClass(Factura.class);
        ReflectionTestUtils.setField(f, "id", FACTURA);
        ReflectionTestUtils.setField(f, "clienteId", UUID.randomUUID());
        ReflectionTestUtils.setField(f, "totalCentavos", total);
        ReflectionTestUtils.setField(f, "estado", estado);
        when(facturas.bloquear(FACTURA)).thenReturn(Optional.of(f));
        when(pagos.sumarPorFactura(FACTURA)).thenReturn(pagado);
        return f;
    }
}
