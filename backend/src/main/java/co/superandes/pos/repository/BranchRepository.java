package co.superandes.pos.repository;

import co.superandes.pos.domain.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repositorio JPA para sucursales ({@code sucursal}).
 */
public interface BranchRepository extends JpaRepository<Branch, Long> {

    List<Branch> findAllByOrderByIdAsc();
}
