package co.superandes.scm.repository;

import co.superandes.scm.domain.InventoryAdjustment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Repositorio JPA para historial de ajustes manuales ({@code ajuste_inventario}).
 */
public interface InventoryAdjustmentRepository
        extends JpaRepository<InventoryAdjustment, Long>, JpaSpecificationExecutor<InventoryAdjustment> {
}
