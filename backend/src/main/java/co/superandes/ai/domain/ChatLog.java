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
 * Historial de consultas al chatbot con registro de herramientas usadas (tabla {@code chat_log}).
 */
@Entity
@Table(name = "chat_log")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long userId;

    @Column(name = "pregunta", nullable = false, columnDefinition = "TEXT")
    private String question;

    @Column(name = "respuesta", nullable = false, columnDefinition = "TEXT")
    private String answer;

    @Column(name = "herramientas_usadas", columnDefinition = "TEXT")
    private String toolsUsed;

    @Column(name = "fecha", nullable = false)
    private Instant date;

    public ChatLog(Long userId, String question, String answer, String toolsUsed, Instant date) {
        this.userId = userId;
        this.question = question;
        this.answer = answer;
        this.toolsUsed = toolsUsed;
        this.date = date;
    }

    @PrePersist
    void prePersist() {
        if (date == null) {
            date = Instant.now();
        }
    }
}
