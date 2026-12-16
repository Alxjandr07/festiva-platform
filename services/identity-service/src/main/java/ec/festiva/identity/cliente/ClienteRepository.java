package ec.festiva.identity.cliente;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ClienteRepository extends JpaRepository<Cliente, UUID> {

    List<Cliente> findAllByOrderByApellidosAscNombresAsc();

    /** La ciudad debe llegar en minúsculas. */
    @Query("select c from Cliente c where lower(c.ciudad) = :ciudad order by c.apellidos, c.nombres")
    List<Cliente> buscarPorCiudad(String ciudad);
}
