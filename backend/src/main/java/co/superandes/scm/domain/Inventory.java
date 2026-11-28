package co.superandes.scm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Stock disponible por producto y sucursal (tabla {@code inventario}).
 */
@Entity
@Table(
        name = "inventario",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_inventario_producto_sucursal",
                columnNames = {"producto_id", "sucursal_id"}
        )
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Inventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Product product;

    @Column(name = "sucursal_id", nullable = false)
    private Long branchId;

    @Column(name = "cantidad", nullable = false)
    private Integer quantity = 0;

    public Inventory(Product product, Long branchId, Integer quantity) {
        this.product = product;
        this.branchId = branchId;
        this.quantity = quantity;
    }
}
