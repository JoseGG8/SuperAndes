package co.superandes.pos.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Venta registrada en punto de venta (tabla {@code venta}).
 */
@Entity
@Table(name = "venta")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sucursal_id", nullable = false)
    private Branch branch;

    @Column(name = "cliente_id")
    private Long customerId;

    @Column(name = "usuario_id", nullable = false)
    private Long userId;

    @Column(name = "fecha", nullable = false)
    private Instant date;

    @Column(name = "total", nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SaleItem> items = new ArrayList<>();

    public Sale(Branch branch, Long customerId, Long userId, Instant date, BigDecimal total) {
        this.branch = branch;
        this.customerId = customerId;
        this.userId = userId;
        this.date = date;
        this.total = total;
    }

    public void addItem(SaleItem item) {
        items.add(item);
        item.setSale(this);
    }

    @PrePersist
    void prePersist() {
        if (date == null) {
            date = Instant.now();
        }
    }
}
