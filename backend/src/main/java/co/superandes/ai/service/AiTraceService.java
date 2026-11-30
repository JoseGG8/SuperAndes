package co.superandes.ai.service;

import co.superandes.ai.domain.AgentLog;
import co.superandes.ai.domain.ChatLog;
import co.superandes.ai.dto.AgentLogResponse;
import co.superandes.ai.dto.ChatLogResponse;
import co.superandes.ai.repository.AgentLogRepository;
import co.superandes.ai.repository.ChatLogRepository;
import co.superandes.shared.exception.BusinessRuleException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Servicio para registrar y consultar la trazabilidad de agentes y chatbot ({@code agent_log} y {@code chat_log}).
 */
@Service
public class AiTraceService {

    private static final int MAX_AGENT_LENGTH = 50;
    private static final int MAX_ACTION_LENGTH = 100;

    private final AgentLogRepository agentLogRepository;
    private final ChatLogRepository chatLogRepository;
    private final Clock clock;

    @Autowired
    public AiTraceService(AgentLogRepository agentLogRepository, ChatLogRepository chatLogRepository) {
        this(agentLogRepository, chatLogRepository, Clock.systemUTC());
    }

    public AiTraceService(
            AgentLogRepository agentLogRepository,
            ChatLogRepository chatLogRepository,
            Clock clock) {
        this.agentLogRepository = agentLogRepository;
        this.chatLogRepository = chatLogRepository;
        this.clock = clock;
    }

    @Transactional
    public AgentLogResponse recordAgentAction(String agent, String action, String input, String output) {
        String cleanAgent = truncate(requireNonBlank(agent, "El nombre del agente es obligatorio"), MAX_AGENT_LENGTH);
        String cleanAction = truncate(requireNonBlank(action, "La acción del agente es obligatoria"), MAX_ACTION_LENGTH);

        AgentLog saved = agentLogRepository.save(new AgentLog(
                cleanAgent,
                cleanAction,
                input,
                output,
                Instant.now(clock)
        ));
        return toAgentLogResponse(saved);
    }

    @Transactional
    public ChatLogResponse recordChatInteraction(Long userId, String question, String answer, String toolsUsed) {
        if (userId == null || userId <= 0) {
            throw new BusinessRuleException("El usuario de la consulta es obligatorio");
        }
        String cleanQuestion = requireNonBlank(question, "La pregunta del usuario es obligatoria");
        String cleanAnswer = requireNonBlank(answer, "La respuesta del chatbot es obligatoria");

        ChatLog saved = chatLogRepository.save(new ChatLog(
                userId,
                cleanQuestion,
                cleanAnswer,
                toolsUsed,
                Instant.now(clock)
        ));
        return toChatLogResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<AgentLogResponse> listAgentLogs(String agent) {
        List<AgentLog> logs = (agent != null && !agent.isBlank())
                ? agentLogRepository.findByAgentIgnoreCaseOrderByDateDescIdDesc(agent.trim())
                : agentLogRepository.findAllByOrderByDateDescIdDesc();
        return logs.stream().map(AiTraceService::toAgentLogResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ChatLogResponse> listChatHistory(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessRuleException("El usuario es obligatorio para consultar historial");
        }
        return chatLogRepository.findByUserIdOrderByDateDescIdDesc(userId).stream()
                .map(AiTraceService::toChatLogResponse)
                .toList();
    }

    private static AgentLogResponse toAgentLogResponse(AgentLog log) {
        return new AgentLogResponse(
                log.getId(),
                log.getAgent(),
                log.getAction(),
                log.getInput(),
                log.getOutput(),
                log.getDate()
        );
    }

    private static ChatLogResponse toChatLogResponse(ChatLog log) {
        return new ChatLogResponse(
                log.getId(),
                log.getUserId(),
                log.getQuestion(),
                log.getAnswer(),
                log.getToolsUsed(),
                log.getDate()
        );
    }

    private static String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException(message);
        }
        return value.trim();
    }

    private static String truncate(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
