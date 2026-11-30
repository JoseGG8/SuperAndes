package co.superandes.ai.repository;

import co.superandes.ai.domain.AgentLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repositorio JPA para consultar y registrar trazas de agentes en {@code agent_log}.
 */
public interface AgentLogRepository extends JpaRepository<AgentLog, Long> {

    List<AgentLog> findAllByOrderByDateDescIdDesc();

    List<AgentLog> findByAgentIgnoreCaseOrderByDateDescIdDesc(String agent);
}
