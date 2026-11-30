package co.superandes.ai.repository;

import co.superandes.ai.domain.ChatLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repositorio JPA para consultar y registrar consultas del chatbot en {@code chat_log}.
 */
public interface ChatLogRepository extends JpaRepository<ChatLog, Long> {

    List<ChatLog> findByUserIdOrderByDateDescIdDesc(Long userId);
}
