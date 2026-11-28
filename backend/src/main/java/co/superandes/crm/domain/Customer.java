package co.superandes.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Cliente registrado en el CRM básico (tabla {@code cliente}).
 */
@Entity
@Table(name = "cliente")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, length = 150)
    private String name;

    @Column(name = "documento", nullable = false, unique = true, length = 50)
    private String document;

    @Column(name = "email", nullable = false, length = 150)
    private String email;

    @Column(name = "fecha_registro", nullable = false)
    private Instant registeredAt;

    public Customer(String name, String document, String email, Instant registeredAt) {
        this.name = name;
        this.document = document;
        this.email = email;
        this.registeredAt = registeredAt;
    }

    @PrePersist
    void prePersist() {
        if (registeredAt == null) {
            registeredAt = Instant.now();
        }
    }
}
