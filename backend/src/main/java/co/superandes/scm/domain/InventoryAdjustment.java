package co.superandes.scm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Registro de ajuste manual de inventario con motivo y auditoría (tabla {@code ajuste_inventario}).
 */
@Entity
@Table(name = "ajuste_inventario")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InventoryAdjustment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Product product;

    @Column(name = "sucursal_id", nullable = false)
    private Long branchId;

    @Column(name = "delta", nullable = false)
    private Integer delta;

    @Column(name = "motivo", nullable = false, length = 255)
    private String reason;

    @Column(name = "usuario_id", nullable = false)
    private Long userId;

    @Column(name = "fecha", nullable = false)
    private Instant date;

    public InventoryAdjustment(Product product, Long branchId, Integer delta, String reason, Long userId, Instant date) {
        this.product = product;
        this.branchId = branchId;
        this.delta = delta;
        this.reason = reason;
        this.userId = userId;
        this.date = date;
    }

    @PrePersist
    void prePersist() {
        if (date == null) {
            date = Instant.now();
        }
    }
}
