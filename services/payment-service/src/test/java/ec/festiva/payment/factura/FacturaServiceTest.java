package ec.festiva.payment.factura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ec.festiva.payment.cache.CacheRedis;
import ec.festiva.payment.cache.Resultado;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Comprueba el cálculo de saldos sin base ni Redis. */
class FacturaServiceTest {

    private static final UUID CLIENTE = UUID.randomUUID();

    private final FacturaRepository repositorio = mock(FacturaRepository.class);
    private final CacheRedis cache = mock(CacheRedis.class);
    private final FacturaService servicio = new FacturaService(repositorio, cache);

    @BeforeEach
    void cacheSiempreVacia() {
        when(cache.obtener(any(), any(), any(), any()))
                .thenAnswer(i -> new Resultado<>(i.<Supplier<?>>getArgument(3).get(), false));
    }

    @Test
    void laFacturaAnuladaNoCuentaEnElSaldo() {
        conFacturas(fila(100_000, 40_000, EstadoFactura.PAGADA_PARCIAL), fila(30_000, 0, EstadoFactura.ANULADA));

        assertThat(servicio.saldo(CLIENTE).datos())
                .isEqualTo(new SaldoRespuesta(CLIENTE, 100_000, 40_000, 60_000, "USD"));
    }

    @Test
    void sumaFacturasEmitidasParcialesYPagadasAlCentavo() {
        conFacturas(fila(22_033, 7_011, EstadoFactura.PAGADA_PARCIAL),
                fila(45_050, 45_050, EstadoFactura.PAGADA),
                fila(1, 0, EstadoFactura.EMITIDA));

        assertThat(servicio.saldo(CLIENTE).datos())
                .isEqualTo(new SaldoRespuesta(CLIENTE, 67_084, 52_061, 15_023, "USD"));
    }

    @Test
    void unClienteSinFacturasDebeCero() {
        conFacturas();

        assertThat(servicio.facturas(CLIENTE).datos()).isEmpty();
        assertThat(servicio.saldo(CLIENTE).datos()).isEqualTo(new SaldoRespuesta(CLIENTE, 0, 0, 0, "USD"));
    }

    @Test
    void cadaFacturaMuestraSuPropioSaldo() {
        conFacturas(fila(100_000, 40_000, EstadoFactura.PAGADA_PARCIAL));

        assertThat(servicio.facturas(CLIENTE).datos()).singleElement()
                .satisfies(f -> assertThat(f.saldoCentavos()).isEqualTo(60_000));
    }

    private void conFacturas(FacturaConPagado... filas) {
        when(repositorio.buscarPorCliente(CLIENTE)).thenReturn(List.of(filas));
    }

    private static FacturaConPagado fila(long total, long pagado, EstadoFactura estado) {
        Factura factura = mock(Factura.class);
        when(factura.getTotalCentavos()).thenReturn(total);
        when(factura.getEstado()).thenReturn(estado);
        FacturaConPagado fila = mock(FacturaConPagado.class);
        when(fila.getFactura()).thenReturn(factura);
        when(fila.getPagadoCentavos()).thenReturn(pagado);
        return fila;
    }
}
