package co.superandes.ai.domain;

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
 * Traza de ejecución e interacción entre agentes de IA (tabla {@code agent_log}).
 */
@Entity
@Table(name = "agent_log")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AgentLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "agente", nullable = false, length = 50)
    private String agent;

    @Column(name = "accion", nullable = false, length = 100)
    private String action;

    @Column(name = "entrada", columnDefinition = "TEXT")
    private String input;

    @Column(name = "salida", columnDefinition = "TEXT")
    private String output;

    @Column(name = "fecha", nullable = false)
    private Instant date;

    public AgentLog(String agent, String action, String input, String output, Instant date) {
        this.agent = agent;
        this.action = action;
        this.input = input;
        this.output = output;
        this.date = date;
    }

    @PrePersist
    void prePersist() {
        if (date == null) {
            date = Instant.now();
        }
    }
}
