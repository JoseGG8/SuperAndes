package co.superandes;

import co.superandes.ai.client.LlmClient;
import co.superandes.ai.client.LlmCompletionResult;
import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.InventoryAnalysisRequest;
import co.superandes.ai.dto.InventoryAnalysisResponse;
import co.superandes.ai.dto.InventoryRecommendationItem;
import co.superandes.ai.service.AiTraceService;
import co.superandes.ai.service.CommercialAgentService;
import co.superandes.ai.service.InventoryAgentService;
import co.superandes.dashboard.dto.ProductTrendPoint;
import co.superandes.scm.dto.InventoryResponse;
import co.superandes.scm.dto.ProductResponse;
import co.superandes.scm.dto.SupplierResponse;
import co.superandes.scm.service.InventoryService;
import co.superandes.scm.service.ProductService;
import co.superandes.scm.service.SupplierService;
import co.superandes.shared.exception.BusinessRuleException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * F4-04 / F4-05: Pruebas unitarias del Agente de Inventario e interacción con el Agente Comercial.
 */
@ExtendWith(MockitoExtension.class)
class InventoryAgentServiceTest {

    @Mock
    private InventoryService inventoryService;

    @Mock
    private ProductService productService;

    @Mock
    private SupplierService supplierService;

    @Mock
    private CommercialAgentService commercialAgentService;

    @Mock
    private LlmClient llmClient;

    @Mock
    private AiTraceService aiTraceService;

    private InventoryAgentService inventoryAgentService;

    @BeforeEach
    void setUp() {
        inventoryAgentService = new InventoryAgentService(
                inventoryService,
                productService,
                supplierService,
                commercialAgentService,
                llmClient,
                aiTraceService,
                new ObjectMapper()
        );
    }

    @Test
    void analyzePrioritizesByCoverageConsultsCommercialAgentAndAdjustsQuantities() {
        InventoryResponse outOfStock = new InventoryResponse(
                10L, 17L, "Detergente Líquido 2L", "Aseo y Hogar", 1L, "Sede Centro", 0, 15, true);
        InventoryResponse lowDeclining = new InventoryResponse(
                11L, 6L, "Café Molido Tradicional 500g", "Granos y Despensa", 1L, "Sede Centro", 4, 15, true);

        when(inventoryService.listCritical(1L)).thenReturn(List.of(lowDeclining, outOfStock));
        when(productService.getById(17L)).thenReturn(new ProductResponse(
                17L, "Detergente Líquido 2L", "Aseo y Hogar", new BigDecimal("14200.00"),
                new BigDecimal("19900.00"), 15, 3L, "Aseo y Hogar Andino S.A.", true));
        when(productService.getById(6L)).thenReturn(new ProductResponse(
                6L, "Café Molido Tradicional 500g", "Granos y Despensa", new BigDecimal("11200.00"),
                new BigDecimal("15900.00"), 15, 1L, "Alimentos del Valle S.A.S.", true));
        when(supplierService.getById(3L)).thenReturn(
                new SupplierResponse(3L, "Aseo y Hogar Andino S.A.", "ventas@aseo.example", true));
        when(supplierService.getById(1L)).thenReturn(
                new SupplierResponse(1L, "Alimentos del Valle S.A.S.", "compras@valle.example", true));

        when(commercialAgentService.tendencia(17L, 30, 1L)).thenReturn(new ProductTrendPoint(
                17L, "Detergente Líquido 2L", "Aseo y Hogar", 40L, 20L,
                new BigDecimal("100.00"), "CRECIENTE", new BigDecimal("2.00")));
        when(commercialAgentService.tendencia(6L, 30, 1L)).thenReturn(new ProductTrendPoint(
                6L, "Café Molido Tradicional 500g", "Granos y Despensa", 5L, 25L,
                new BigDecimal("-80.00"), "DECRECIENTE", new BigDecimal("1.00")));
        when(llmClient.complete(any())).thenReturn(LlmCompletionResult.fallback("Sin clave"));

        InventoryAnalysisResponse response = inventoryAgentService.analyze(new InventoryAnalysisRequest(1L, 14));

        assertTrue(response.aiGenerated());
        assertEquals(AiConstants.HUMAN_VALIDATION_LABEL, response.disclaimer());
        assertFalse(response.usedLlm());
        assertTrue(response.commercialAgentConsulted());
        assertEquals(2, response.totalCriticalItems());

        InventoryRecommendationItem first = response.recommendations().getFirst();
        assertEquals(17L, first.productId());
        assertEquals("CRITICA", first.priority());
        assertEquals(new BigDecimal("0.0"), first.coverageDays());
        assertEquals("CRECIENTE", first.commercialTrend());
        assertEquals(30, first.baseSuggestedQuantity());
        assertEquals(38, first.suggestedQuantity());
        assertTrue(first.justification().contains("+25%"));

        InventoryRecommendationItem second = response.recommendations().get(1);
        assertEquals(6L, second.productId());
        assertEquals("ALTA", second.priority());
        assertEquals(new BigDecimal("4.0"), second.coverageDays());
        assertEquals("DECRECIENTE", second.commercialTrend());
        assertEquals(26, second.baseSuggestedQuantity());
        assertEquals(19, second.suggestedQuantity());
        assertTrue(second.justification().contains("-25%"));

        verify(aiTraceService, times(2)).recordAgentAction(
                eq("INVENTARIO"), eq("CONSULTAR_TENDENCIA_COMERCIAL"), anyString(), anyString());
        verify(aiTraceService).recordAgentAction(
                eq("INVENTARIO"), eq("ANALIZAR_INVENTARIO"), anyString(), anyString());
    }

    @Test
    void handlesEmptyCriticalListZeroSalesCoverageAndToolHelpers() {
        when(inventoryService.listCritical(null)).thenReturn(List.of());

        InventoryAnalysisResponse empty = inventoryAgentService.analyze(null);
        assertEquals(0, empty.totalCriticalItems());
        assertFalse(empty.commercialAgentConsulted());
        assertTrue(empty.executiveSummary().contains("No se detectaron"));
        verifyNoInteractions(llmClient);

        InventoryResponse stagnantLow = new InventoryResponse(
                99L, 33L, "Pan Integral", "Panadería", 2L, "Sede Norte", 5, 20, true);
        when(inventoryService.listCritical(2L)).thenReturn(List.of(stagnantLow));
        when(productService.getById(33L)).thenReturn(new ProductResponse(
                33L, "Pan Integral", "Panadería", new BigDecimal("4100.00"),
                new BigDecimal("6200.00"), 20, 5L, "El Trigo", true));
        when(supplierService.getById(5L)).thenReturn(new SupplierResponse(5L, "El Trigo", "c@trigo.example", true));
        when(commercialAgentService.tendencia(33L, 30, 2L)).thenReturn(new ProductTrendPoint(
                33L, "Pan Integral", "Panadería", 0L, 0L,
                BigDecimal.ZERO.setScale(2), "SIN_DATOS", BigDecimal.ZERO.setScale(2)));
        when(llmClient.complete(any())).thenReturn(LlmCompletionResult.ok("Reponer Pan Integral con El Trigo.", List.of(), false));

        InventoryAnalysisResponse single = inventoryAgentService.analyze(new InventoryAnalysisRequest(2L, 14));
        assertTrue(single.usedLlm());
        assertNull(single.recommendations().getFirst().coverageDays());
        assertEquals(35, single.recommendations().getFirst().suggestedQuantity());

        assertEquals("El Trigo", inventoryAgentService.proveedorDe(33L).name());
        inventoryAgentService.stockPorSucursal(33L);
        verify(inventoryService).list(null, 33L, null);

        assertThrows(BusinessRuleException.class, () ->
                inventoryAgentService.analyze(new InventoryAnalysisRequest(null, 0)));
    }
}
