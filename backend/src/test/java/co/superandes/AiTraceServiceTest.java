package co.superandes;

import co.superandes.ai.domain.AgentLog;
import co.superandes.ai.domain.ChatLog;
import co.superandes.ai.dto.AgentLogResponse;
import co.superandes.ai.dto.ChatLogResponse;
import co.superandes.ai.repository.AgentLogRepository;
import co.superandes.ai.repository.ChatLogRepository;
import co.superandes.ai.service.AiTraceService;
import co.superandes.shared.exception.BusinessRuleException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * F4-02: Pruebas unitarias para el registro y consulta de trazabilidad en agent_log y chat_log.
 */
@ExtendWith(MockitoExtension.class)
class AiTraceServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-11-29T21:00:00Z");

    @Mock
    private AgentLogRepository agentLogRepository;

    @Mock
    private ChatLogRepository chatLogRepository;

    private AiTraceService aiTraceService;

    @BeforeEach
    void setUp() {
        aiTraceService = new AiTraceService(
                agentLogRepository,
                chatLogRepository,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void recordAgentActionPersistsSanitizedLogWithTimestamp() {
        when(agentLogRepository.save(any(AgentLog.class))).thenAnswer(inv -> {
            AgentLog entity = inv.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", 10L);
            return entity;
        });

        AgentLogResponse response = aiTraceService.recordAgentAction(
                "  INVENTARIO  ",
                "  CONSULTAR_TENDENCIA  ",
                "{\"productId\":1}",
                "{\"trend\":\"CRECIENTE\"}"
        );

        ArgumentCaptor<AgentLog> captor = ArgumentCaptor.forClass(AgentLog.class);
        verify(agentLogRepository).save(captor.capture());
        assertEquals("INVENTARIO", captor.getValue().getAgent());
        assertEquals("CONSULTAR_TENDENCIA", captor.getValue().getAction());
        assertEquals(FIXED_NOW, captor.getValue().getDate());
        assertEquals(10L, response.id());
    }

    @Test
    void recordChatInteractionAndListHistoryByUser() {
        when(chatLogRepository.save(any(ChatLog.class))).thenAnswer(inv -> {
            ChatLog entity = inv.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", 5L);
            return entity;
        });
        when(chatLogRepository.findByUserIdOrderByDateDescIdDesc(1L)).thenReturn(List.of(
                new ChatLog(1L, "¿Cuál producto vende más?", "Papel Higiénico", "topProductos", FIXED_NOW)
        ));

        ChatLogResponse saved = aiTraceService.recordChatInteraction(
                1L, "¿Cuál producto vende más?", "Papel Higiénico", "topProductos");
        List<ChatLogResponse> history = aiTraceService.listChatHistory(1L);

        assertEquals(5L, saved.id());
        assertEquals(1, history.size());
        assertEquals("topProductos", history.getFirst().toolsUsed());
    }

    @Test
    void validatesRequiredFieldsAndFiltersAgentLogs() {
        assertThrows(BusinessRuleException.class, () ->
                aiTraceService.recordAgentAction(" ", "ANALIZAR", "in", "out"));
        assertThrows(BusinessRuleException.class, () ->
                aiTraceService.recordChatInteraction(null, "Pregunta", "Respuesta", null));
        assertThrows(BusinessRuleException.class, () ->
                aiTraceService.recordChatInteraction(1L, " ", "Respuesta", null));

        aiTraceService.listAgentLogs("  COMERCIAL ");
        verify(agentLogRepository).findByAgentIgnoreCaseOrderByDateDescIdDesc("COMERCIAL");

        aiTraceService.listAgentLogs(null);
        verify(agentLogRepository).findAllByOrderByDateDescIdDesc();
    }
}
