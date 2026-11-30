package co.superandes;

import co.superandes.ai.client.LlmClient;
import co.superandes.ai.client.LlmCompletionResult;
import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.CommercialAnalysisRequest;
import co.superandes.ai.dto.CommercialAnalysisResponse;
import co.superandes.ai.service.AiTraceService;
import co.superandes.ai.service.CommercialAgentService;
import co.superandes.dashboard.dto.BranchSalesPoint;
import co.superandes.dashboard.dto.LowTurnoverProductPoint;
import co.superandes.dashboard.dto.ProductTrendPoint;
import co.superandes.dashboard.dto.TopProductPoint;
import co.superandes.dashboard.service.DashboardService;
import co.superandes.shared.exception.BusinessRuleException;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * F4-03: Pruebas unitarias del Agente Comercial (herramientas deterministas, fallback y trazabilidad).
 */
@ExtendWith(MockitoExtension.class)
class CommercialAgentServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-11-29T18:00:00Z"), ZoneOffset.UTC);

    @Mock
    private DashboardService dashboardService;

    @Mock
    private LlmClient llmClient;

    @Mock
    private AiTraceService aiTraceService;

    private CommercialAgentService commercialAgentService;

    @BeforeEach
    void setUp() {
        commercialAgentService = new CommercialAgentService(
                dashboardService,
                llmClient,
                aiTraceService,
                new ObjectMapper(),
                FIXED_CLOCK
        );
    }

    @Test
    void analyzeUsesLlmNarrativeWhenAvailableAndRecordsTrace() {
        LocalDate from = LocalDate.of(2026, 10, 31);
        LocalDate to = LocalDate.of(2026, 11, 29);

        mockCommercialData(from, to);
        when(llmClient.complete(any()))
                .thenReturn(LlmCompletionResult.ok("Sede Norte lidera con Arroz 1kg en alza.", List.of(), false));

        CommercialAnalysisResponse response = commercialAgentService.analyze(null);

        assertTrue(response.aiGenerated());
        assertEquals(AiConstants.HUMAN_VALIDATION_LABEL, response.disclaimer());
        assertTrue(response.usedLlm());
        assertEquals("Sede Norte lidera con Arroz 1kg en alza.", response.executiveSummary());
        assertEquals(1, response.growingProducts().size());
        assertEquals(1, response.decliningProducts().size());
        assertEquals(1, response.lowTurnoverProducts().size());
        verify(aiTraceService).recordAgentAction(eq("COMERCIAL"), eq("ANALIZAR_COMERCIAL"), anyString(), anyString());
    }

    @Test
    void analyzeFallsBackDeterministicallyWhenLlmFails() {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 29);

        mockCommercialData(from, to);
        when(llmClient.complete(any())).thenReturn(LlmCompletionResult.fallback("Timeout"));

        CommercialAnalysisResponse response = commercialAgentService.analyze(
                new CommercialAnalysisRequest(from, to, null, null, 30, 5));

        assertTrue(response.aiGenerated());
        assertFalse(response.usedLlm());
        assertEquals(AiConstants.HUMAN_VALIDATION_LABEL, response.disclaimer());
        assertTrue(response.executiveSummary().contains("Sede Norte"));
        assertTrue(response.executiveSummary().contains("Arroz Blanco"));
        assertEquals(3, response.suggestedActions().size());
    }

    @Test
    void analyzeReportsInsufficientDataExplicitlyAndValidatesDates() {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 29);

        when(dashboardService.getSalesByBranch(from, to, null, null)).thenReturn(List.of(
                new BranchSalesPoint(1L, "Sede Centro", BigDecimal.ZERO, 0L)
        ));
        when(dashboardService.getProductSales(from, to, null, null, 10)).thenReturn(List.of());
        when(dashboardService.getProductTrends(to, 30, null, null)).thenReturn(List.of());
        when(dashboardService.getLowTurnoverProducts(from, to, null, null, 5)).thenReturn(List.of());

        CommercialAnalysisResponse response = commercialAgentService.analyze(
                new CommercialAnalysisRequest(from, to, null, null, null, null));

        assertFalse(response.usedLlm());
        assertTrue(response.executiveSummary().contains("No hay información suficiente"));
        verifyNoInteractions(llmClient);

        assertThrows(BusinessRuleException.class, () -> commercialAgentService.analyze(
                new CommercialAnalysisRequest(to, from, null, null, null, null)));
    }

    @Test
    void tendenciaToolDelegatesToDashboardService() {
        ProductTrendPoint expected = new ProductTrendPoint(
                17L, "Detergente 2L", "Aseo y Hogar", 40L, 15L,
                new BigDecimal("166.67"), "CRECIENTE", new BigDecimal("1.83")
        );
        when(dashboardService.getProductTrend(17L, 30, 1L)).thenReturn(expected);

        ProductTrendPoint actual = commercialAgentService.tendencia(17L, 30, 1L);
        assertEquals("CRECIENTE", actual.trend());
    }

    private void mockCommercialData(LocalDate from, LocalDate to) {
        when(dashboardService.getSalesByBranch(from, to, null, null)).thenReturn(List.of(
                new BranchSalesPoint(2L, "Sede Norte", new BigDecimal("3500000.00"), 80L),
                new BranchSalesPoint(1L, "Sede Centro", new BigDecimal("2100000.00"), 50L)
        ));
        when(dashboardService.getProductSales(from, to, null, null, 10)).thenReturn(List.of(
                new TopProductPoint(1L, "Arroz Blanco", "Granos", 65L, new BigDecimal("292500.00"))
        ));
        when(dashboardService.getProductTrends(to, 30, null, null)).thenReturn(List.of(
                new ProductTrendPoint(1L, "Arroz Blanco", "Granos", 45L, 20L,
                        new BigDecimal("125.00"), "CRECIENTE", new BigDecimal("2.17")),
                new ProductTrendPoint(3L, "Frijol Bola Roja", "Granos", 10L, 30L,
                        new BigDecimal("-66.67"), "DECRECIENTE", new BigDecimal("1.33"))
        ));
        when(dashboardService.getLowTurnoverProducts(from, to, null, null, 5)).thenReturn(List.of(
                new LowTurnoverProductPoint(8L, "Sal Marina Gourmet", "Granos", 2L, 285L)
        ));
    }
}
