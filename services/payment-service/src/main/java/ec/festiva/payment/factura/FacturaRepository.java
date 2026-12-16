package ec.festiva.payment.factura;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FacturaRepository extends JpaRepository<Factura, UUID> {

    /** Todo en una sola consulta, para que la factura y sus pagos correspondan al mismo momento. */
    @Query("""
            select f as factura,
                   (select coalesce(sum(p.montoCentavos), 0) from Pago p where p.facturaId = f.id) as pagadoCentavos
            from Factura f
            where f.clienteId = :clienteId
            order by f.emitidaEn desc, f.numero desc
            """)
    List<FacturaConPagado> buscarPorCliente(UUID clienteId);
}
