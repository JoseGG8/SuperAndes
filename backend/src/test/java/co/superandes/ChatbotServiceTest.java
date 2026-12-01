package co.superandes;

import co.superandes.ai.client.LlmClient;
import co.superandes.ai.client.LlmCompletionResult;
import co.superandes.ai.client.LlmToolCall;
import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.ChatbotAnswerResponse;
import co.superandes.ai.dto.ChatbotQuestionRequest;
import co.superandes.ai.service.AiTraceService;
import co.superandes.ai.service.ChatbotService;
import co.superandes.dashboard.dto.BranchSalesPoint;
import co.superandes.dashboard.dto.DashboardKpisResponse;
import co.superandes.dashboard.dto.KpiMetricResponse;
import co.superandes.dashboard.dto.LowTurnoverProductPoint;
import co.superandes.dashboard.dto.TopProductPoint;
import co.superandes.dashboard.service.DashboardService;
import co.superandes.scm.domain.PurchaseOrderStatus;
import co.superandes.scm.dto.InventoryResponse;
import co.superandes.scm.dto.PurchaseOrderResponse;
import co.superandes.scm.service.InventoryService;
import co.superandes.scm.service.PurchaseOrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * F4-07 / F4-08 / F4-09: Pruebas unitarias de function calling, fallback y manejo de "sin información" del chatbot.
 */
@ExtendWith(MockitoExtension.class)
class ChatbotServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-11-29T18:00:00Z"), ZoneOffset.UTC);

    @Mock
    private DashboardService dashboardService;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private PurchaseOrderService purchaseOrderService;

    @Mock
    private LlmClient llmClient;

    @Mock
    private AiTraceService aiTraceService;

    private ChatbotService chatbotService;

    @BeforeEach
    void setUp() {
        chatbotService = new ChatbotService(
                dashboardService,
                inventoryService,
                purchaseOrderService,
                llmClient,
                aiTraceService,
                new ObjectMapper(),
                FIXED_CLOCK
        );
    }

    @Test
    void askUsesLlmFunctionCallingAgainstRealServicesAndLogsChat() {
        LocalDate from = LocalDate.of(2026, 10, 31);
        LocalDate to = LocalDate.of(2026, 11, 29);

        when(llmClient.complete(anyList(), anyList())).thenReturn(LlmCompletionResult.ok(
                "",
                List.of(new LlmToolCall("call_1", "productosMasVendidos", "{\"sucursalId\":1}")),
                false
        ));
        when(dashboardService.getTopProducts(from, to, 1L, null)).thenReturn(List.of(
                new TopProductPoint(19L, "Papel Higiénico Triple Hoja x12", "Aseo y Hogar", 40L, new BigDecimal("756000.00"))
        ));
        when(llmClient.complete(anyList())).thenReturn(
                LlmCompletionResult.ok("El producto más vendido en Sede Centro es Papel Higiénico Triple Hoja x12 (40 uds).", List.of(), false)
        );

        ChatbotAnswerResponse response = chatbotService.ask(
                new ChatbotQuestionRequest("¿Qué producto vende más en Sede Centro?", null, null, null, null),
                2L
        );

        assertTrue(response.aiGenerated());
        assertEquals(AiConstants.HUMAN_VALIDATION_LABEL, response.disclaimer());
        assertTrue(response.usedLlm());
        assertTrue(response.hasEnoughInformation());
        assertEquals(List.of("productosMasVendidos"), response.toolsUsed());
        assertTrue(response.answer().contains("Papel Higiénico"));
        verify(aiTraceService).recordChatInteraction(
                eq(2L),
                eq("¿Qué producto vende más en Sede Centro?"),
                eq(response.answer()),
                eq("productosMasVendidos")
        );
    }

    @Test
    void askFallsBackDeterministicallyAcrossBusinessQuestionsWhenLlmFails() {
        LocalDate from = LocalDate.of(2026, 10, 31);
        LocalDate to = LocalDate.of(2026, 11, 29);

        when(llmClient.complete(anyList(), anyList())).thenReturn(LlmCompletionResult.fallback("Sin LLM"));

        when(inventoryService.listCritical(null)).thenReturn(List.of(
                new InventoryResponse(1L, 17L, "Detergente Líquido 2L", "Aseo", 1L, "Sede Centro", 0, 15, true)
        ));
        ChatbotAnswerResponse stockout = chatbotService.ask(
                new ChatbotQuestionRequest("¿Qué productos tienen riesgo de agotamiento?", null, null, null, null), 1L);
        assertFalse(stockout.usedLlm());
        assertTrue(stockout.hasEnoughInformation());
        assertTrue(stockout.answer().contains("Detergente Líquido 2L"));

        when(dashboardService.getSalesByBranch(from, to, null, null)).thenReturn(List.of(
                new BranchSalesPoint(2L, "Sede Norte", new BigDecimal("3700000.00"), 80L),
                new BranchSalesPoint(3L, "Sede Poblado", new BigDecimal("1800000.00"), 60L)
        ));
        ChatbotAnswerResponse lowestBranch = chatbotService.ask(
                new ChatbotQuestionRequest("¿Cuál es la sucursal con menores ventas?", null, null, null, null), 1L);
        assertTrue(lowestBranch.answer().contains("Sede Poblado"));

        when(purchaseOrderService.list(PurchaseOrderStatus.PENDIENTE, null, null)).thenReturn(List.of(
                new PurchaseOrderResponse(9L, 3L, "Aseo y Hogar Andino S.A.", 1L, "Sede Centro", 2L,
                        PurchaseOrderStatus.PENDIENTE, Instant.now(), to.plusDays(3), null, List.of())
        ));
        ChatbotAnswerResponse pending = chatbotService.ask(
                new ChatbotQuestionRequest("¿Qué proveedores tienen pedidos pendientes?", null, null, null, null), 1L);
        assertTrue(pending.answer().contains("Aseo y Hogar Andino S.A."));

        when(dashboardService.getLowTurnoverProducts(from, to, null, null, 5)).thenReturn(List.of(
                new LowTurnoverProductPoint(8L, "Sal Marina Gourmet 500g", "Granos", 2L, 285L)
        ));
        ChatbotAnswerResponse lowRot = chatbotService.ask(
                new ChatbotQuestionRequest("¿Qué productos tienen baja rotación?", null, null, null, null), 1L);
        assertTrue(lowRot.answer().contains("Sal Marina Gourmet"));

        when(dashboardService.getKpis(from, to, null, null)).thenReturn(new DashboardKpisResponse(
                from, to, null, null, List.of(new KpiMetricResponse(
                        "MARGEN_BRUTO", "Margen bruto %", new BigDecimal("30.46"), "%",
                        "d", "f", "p", "s", "i"))
        ));
        ChatbotAnswerResponse kpiResp = chatbotService.ask(
                new ChatbotQuestionRequest("¿Cuál es el margen bruto y los KPIs?", null, null, null, null), 1L);
        assertTrue(kpiResp.answer().contains("30.46"));
    }

    @Test
    void askExplicitlyReportsNoInformationForOutOfScopeOrEmptyQuestions() {
        when(llmClient.complete(anyList(), anyList())).thenReturn(LlmCompletionResult.fallback("Sin LLM"));

        ChatbotAnswerResponse weather = chatbotService.ask(
                new ChatbotQuestionRequest("¿Cómo estará el clima mañana en Bogotá?", null, null, null, null), 1L);
        assertFalse(weather.hasEnoughInformation());
        assertTrue(weather.toolsUsed().isEmpty());
        assertTrue(weather.answer().contains("No tengo información suficiente"));

        LocalDate from = LocalDate.of(2026, 10, 31);
        LocalDate to = LocalDate.of(2026, 11, 29);
        when(dashboardService.getTopProducts(from, to, null, "Electrónica")).thenReturn(List.of());
        ChatbotAnswerResponse emptyFilter = chatbotService.ask(
                new ChatbotQuestionRequest("¿Cuáles fueron los productos más vendidos?", null, null, null, "Electrónica"), 1L);
        assertFalse(emptyFilter.hasEnoughInformation());
        assertTrue(emptyFilter.answer().contains("No hay datos registrados"));
        verify(aiTraceService).recordChatInteraction(eq(1L), any(), any(), eq(""));
    }
}
