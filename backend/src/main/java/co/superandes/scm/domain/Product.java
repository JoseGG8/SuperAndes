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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Producto del catálogo con baja lógica y umbral de stock mínimo (tabla {@code producto}).
 */
@Entity
@Table(name = "producto")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, length = 150)
    private String name;

    @Column(name = "categoria", nullable = false, length = 100)
    private String category;

    @Column(name = "costo", nullable = false, precision = 12, scale = 2)
    private BigDecimal cost;

    @Column(name = "precio", nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "stock_minimo", nullable = false)
    private Integer minStock;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proveedor_id", nullable = false)
    private Supplier supplier;

    @Column(name = "activo", nullable = false)
    private Boolean active = Boolean.TRUE;

    public Product(String name, String category, BigDecimal cost, BigDecimal price, Integer minStock, Supplier supplier) {
        this.name = name;
        this.category = category;
        this.cost = cost;
        this.price = price;
        this.minStock = minStock;
        this.supplier = supplier;
        this.active = Boolean.TRUE;
    }
}
