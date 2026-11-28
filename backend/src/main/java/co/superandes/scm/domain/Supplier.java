package co.superandes.scm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Proveedor de productos con baja lógica (tabla {@code proveedor}).
 */
@Entity
@Table(name = "proveedor")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Supplier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, length = 150)
    private String name;

    @Column(name = "contacto", nullable = false, length = 200)
    private String contact;

    @Column(name = "activo", nullable = false)
    private Boolean active = Boolean.TRUE;

    public Supplier(String name, String contact) {
        this.name = name;
        this.contact = contact;
        this.active = Boolean.TRUE;
    }
}
