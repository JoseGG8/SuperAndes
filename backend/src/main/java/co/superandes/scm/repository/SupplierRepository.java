package co.superandes.scm.repository;

import co.superandes.scm.domain.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repositorio JPA para proveedores ({@code proveedor}).
 */
public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    List<Supplier> findAllByOrderByIdAsc();

    List<Supplier> findByActiveOrderByIdAsc(boolean active);
}
