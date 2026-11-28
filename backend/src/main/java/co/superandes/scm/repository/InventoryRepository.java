package co.superandes.scm.repository;

import co.superandes.scm.domain.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Repositorio JPA para inventario por producto y sucursal ({@code inventario}).
 */
public interface InventoryRepository extends JpaRepository<Inventory, Long>, JpaSpecificationExecutor<Inventory> {

    @Query("""
            SELECT i FROM Inventory i
            JOIN FETCH i.product p
            WHERE p.id = :productId AND i.branchId = :branchId
            """)
    Optional<Inventory> findByProductIdAndBranchId(
            @Param("productId") Long productId,
            @Param("branchId") Long branchId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Inventory i
            SET i.quantity = i.quantity + :delta
            WHERE i.product.id = :productId
              AND i.branchId = :branchId
              AND (i.quantity + :delta) >= 0
            """)
    int adjustStockAtomically(
            @Param("productId") Long productId,
            @Param("branchId") Long branchId,
            @Param("delta") int delta);
}
