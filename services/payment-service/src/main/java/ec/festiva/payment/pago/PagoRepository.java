package ec.festiva.payment.pago;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PagoRepository extends JpaRepository<Pago, UUID> {

    Optional<Pago> findByClaveIdempotencia(String claveIdempotencia);

    @Query("select coalesce(sum(p.montoCentavos), 0) from Pago p where p.facturaId = :facturaId")
    long sumarPorFactura(UUID facturaId);
}
