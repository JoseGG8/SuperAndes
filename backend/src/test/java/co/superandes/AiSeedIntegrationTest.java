package co.superandes;

import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.ChatbotAnswerResponse;
import co.superandes.ai.dto.ChatbotQuestionRequest;
import co.superandes.ai.dto.CommercialAnalysisResponse;
import co.superandes.ai.dto.InventoryAnalysisResponse;
import co.superandes.ai.service.AiTraceService;
import co.superandes.ai.service.ChatbotService;
import co.superandes.ai.service.CommercialAgentService;
import co.superandes.ai.service.InventoryAgentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * F5-03 / F5-04: Pruebas de integración contra PostgreSQL semilla V2 para los agentes IA
 * y la batería de 10 preguntas del chatbot (8 con datos reales y 2 sin información).
 */
@SpringBootTest
@Transactional
@TestPropertySource(properties = "app.ai.llm.api-key=")
class AiSeedIntegrationTest {

    private final CommercialAgentService commercialAgentService;
    private final InventoryAgentService inventoryAgentService;
    private final ChatbotService chatbotService;
    private final AiTraceService aiTraceService;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    AiSeedIntegrationTest(
            CommercialAgentService commercialAgentService,
            InventoryAgentService inventoryAgentService,
            ChatbotService chatbotService,
            AiTraceService aiTraceService,
            JdbcTemplate jdbcTemplate) {
        this.commercialAgentService = commercialAgentService;
        this.inventoryAgentService = inventoryAgentService;
        this.chatbotService = chatbotService;
        this.aiTraceService = aiTraceService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Test
    void commercialAndInventoryAgentsWorkEndToEndAgainstSeedData() {
        CommercialAnalysisResponse commercial = commercialAgentService.analyze(null);
        assertTrue(commercial.aiGenerated());
        assertEquals(AiConstants.HUMAN_VALIDATION_LABEL, commercial.disclaimer());
        assertEquals(10, commercial.growingProducts().size());
        assertEquals(10, commercial.decliningProducts().size());
        assertEquals(6, commercial.lowTurnoverProducts().size());

        InventoryAnalysisResponse inventory = inventoryAgentService.analyze(null);
        assertTrue(inventory.aiGenerated());
        assertEquals(AiConstants.HUMAN_VALIDATION_LABEL, inventory.disclaimer());
        assertTrue(inventory.commercialAgentConsulted());
        assertEquals(26, inventory.totalCriticalItems());
        assertEquals(0, inventory.recommendations().getFirst().currentStock());

        assertFalse(aiTraceService.listAgentLogs("INVENTARIO").isEmpty());
        assertFalse(aiTraceService.listAgentLogs("COMERCIAL").isEmpty());
    }

    @Test
    void chatbotAnswersEightDomainQuestionsAndRejectsTwoOutOfScopeQuestions() {
        LocalDate seedToday = jdbcTemplate.queryForObject(
                "SELECT CAST(MAX(fecha) AT TIME ZONE 'UTC' AS DATE) FROM venta",
                LocalDate.class
        );
        LocalDate from = seedToday.minusDays(29);
        Long adminId = jdbcTemplate.queryForObject(
                "SELECT id FROM usuario WHERE email = 'admin@superandes.co'",
                Long.class
        );

        List<QuestionExpectation> battery = List.of(
                new QuestionExpectation("¿Cuáles son los productos con riesgo de agotamiento?", true, "riesgoAgotamiento"),
                new QuestionExpectation("¿Cuál es la sucursal con menores ventas?", true, "sucursalMenoresVentas"),
                new QuestionExpectation("¿Cuáles son los productos más vendidos?", true, "productosMasVendidos"),
                new QuestionExpectation("¿Qué proveedores tienen pedidos pendientes?", true, "proveedoresPedidosPendientes"),
                new QuestionExpectation("¿Cuál es el valor de los KPIs y el margen bruto?", true, "consultarKpis"),
                new QuestionExpectation("¿Qué productos muestran baja rotación?", true, "productosBajaRotacion"),
                new QuestionExpectation("¿Cuánto fueron las ventas totales y el ticket promedio?", true, "consultarKpis"),
                new QuestionExpectation("¿Qué inventario está bajo mínimo para reponer en Sede Centro?", true, "riesgoAgotamiento"),
                new QuestionExpectation("¿Cuál es el pronóstico del clima en Bogotá mañana?", false, null),
                new QuestionExpectation("¿Quién ganó la final del mundial de fútbol?", false, null)
        );

        for (QuestionExpectation item : battery) {
            ChatbotAnswerResponse response = chatbotService.ask(
                    new ChatbotQuestionRequest(item.question(), from, seedToday, null, null),
                    adminId
            );
            assertTrue(response.aiGenerated());
            assertEquals(AiConstants.HUMAN_VALIDATION_LABEL, response.disclaimer());
            assertEquals(item.hasInfo(), response.hasEnoughInformation(), () -> "Pregunta: " + item.question());
            if (item.expectedTool() != null) {
                assertTrue(response.toolsUsed().contains(item.expectedTool()),
                        () -> "Faltó herramienta " + item.expectedTool() + " en: " + item.question());
            } else {
                assertTrue(response.toolsUsed().isEmpty());
                assertTrue(response.answer().contains("No tengo información suficiente"));
            }
        }

        assertEquals(10, aiTraceService.listChatHistory(adminId).size());
    }

    private record QuestionExpectation(String question, boolean hasInfo, String expectedTool) {
    }
}
