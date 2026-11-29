package co.superandes.crm.repository;

import co.superandes.crm.domain.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repositorio JPA para clientes ({@code cliente}).
 */
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    List<Customer> findAllByOrderByIdAsc();

    List<Customer> findByDocumentContainingIgnoreCaseOrderByIdAsc(String document);

    boolean existsByDocumentIgnoreCase(String document);
}
