package ec.festiva.payment.factura;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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

    /** SELECT ... FOR UPDATE: nadie más puede pagar esta factura hasta que termine la transacción. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Factura f where f.id = :id")
    Optional<Factura> bloquear(UUID id);
}
