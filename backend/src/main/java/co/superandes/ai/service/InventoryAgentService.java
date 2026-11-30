package co.superandes.ai.service;

import co.superandes.ai.client.LlmClient;
import co.superandes.ai.client.LlmCompletionResult;
import co.superandes.ai.client.LlmMessage;
import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.InventoryAnalysisRequest;
import co.superandes.ai.dto.InventoryAnalysisResponse;
import co.superandes.ai.dto.InventoryRecommendationItem;
import co.superandes.dashboard.dto.ProductTrendPoint;
import co.superandes.scm.dto.InventoryResponse;
import co.superandes.scm.dto.ProductResponse;
import co.superandes.scm.dto.SupplierResponse;
import co.superandes.scm.service.InventoryService;
import co.superandes.scm.service.ProductService;
import co.superandes.scm.service.SupplierService;
import co.superandes.shared.exception.BusinessRuleException;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Agente de Inventario (F4-04, F4-05): prioriza productos críticos por cobertura en días,
 * consulta la tendencia al Agente Comercial para ajustar la reposición y redacta con respaldo determinista.
 */
@Service
public class InventoryAgentService {

    public static final String AGENT_NAME = "INVENTARIO";
    private static final int DEFAULT_COVERAGE_DAYS = 14;
    private static final int TREND_DAYS = 30;
    private static final BigDecimal CRITICAL_COVERAGE_THRESHOLD = new BigDecimal("3.0");
    private static final BigDecimal HIGH_COVERAGE_THRESHOLD = new BigDecimal("7.0");
    private static final BigDecimal NO_SALES_SORT_SENTINEL = new BigDecimal("999999.0");

    private final InventoryService inventoryService;
    private final ProductService productService;
    private final SupplierService supplierService;
    private final CommercialAgentService commercialAgentService;
    private final LlmClient llmClient;
    private final AiTraceService aiTraceService;
    private final ObjectMapper objectMapper;

    public InventoryAgentService(
            InventoryService inventoryService,
            ProductService productService,
            SupplierService supplierService,
            CommercialAgentService commercialAgentService,
            LlmClient llmClient,
            AiTraceService aiTraceService,
            ObjectMapper objectMapper) {
        this.inventoryService = inventoryService;
        this.productService = productService;
        this.supplierService = supplierService;
        this.commercialAgentService = commercialAgentService;
        this.llmClient = llmClient;
        this.aiTraceService = aiTraceService;
        this.objectMapper = objectMapper;
    }

    public List<InventoryResponse> productosBajoMinimo(Long branchId) {
        return inventoryService.listCritical(branchId);
    }

    public List<InventoryResponse> stockPorSucursal(Long productId) {
        if (productId == null) {
            throw new BusinessRuleException("El identificador de producto es obligatorio");
        }
        return inventoryService.list(null, productId, null);
    }

    public SupplierResponse proveedorDe(Long productId) {
        if (productId == null) {
            throw new BusinessRuleException("El identificador de producto es obligatorio");
        }
        ProductResponse product = productService.getById(productId);
        return supplierService.getById(product.supplierId());
    }

    public InventoryAnalysisResponse analyze(InventoryAnalysisRequest request) {
        InventoryAnalysisRequest safeReq = request != null
                ? request
                : new InventoryAnalysisRequest(null, null);

        Long branchId = safeReq.sucursalId();
        int targetCoverageDays = safeReq.diasCoberturaObjetivo() != null
                ? safeReq.diasCoberturaObjetivo()
                : DEFAULT_COVERAGE_DAYS;
        if (targetCoverageDays < 1 || targetCoverageDays > 90) {
            throw new BusinessRuleException("Los días de cobertura objetivo deben estar entre 1 y 90");
        }

        List<InventoryResponse> criticalItems = productosBajoMinimo(branchId);
        if (criticalItems.isEmpty()) {
            String emptySummary = "No se detectaron productos con stock en cero o por debajo del mínimo en el alcance consultado.";
            aiTraceService.recordAgentAction(
                    AGENT_NAME,
                    "ANALIZAR_INVENTARIO",
                    toJson(Map.of("sucursalId", branchId != null ? branchId : "TODAS", "diasCoberturaObjetivo", targetCoverageDays)),
                    toJson(Map.of("totalCriticalItems", 0, "usedLlm", false))
            );
            return new InventoryAnalysisResponse(
                    true,
                    AiConstants.HUMAN_VALIDATION_LABEL,
                    false,
                    branchId,
                    targetCoverageDays,
                    0,
                    false,
                    List.of(),
                    emptySummary
            );
        }

        Map<Long, ProductResponse> productCache = new HashMap<>();
        Map<Long, SupplierResponse> supplierCache = new HashMap<>();
        List<InventoryRecommendationItem> recommendations = new ArrayList<>(criticalItems.size());

        for (InventoryResponse item : criticalItems) {
            ProductResponse product = productCache.computeIfAbsent(
                    item.productId(), productService::getById);
            SupplierResponse supplier = supplierCache.computeIfAbsent(
                    product.supplierId(), supplierService::getById);

            ProductTrendPoint trend = commercialAgentService.tendencia(
                    item.productId(), TREND_DAYS, item.branchId());
            aiTraceService.recordAgentAction(
                    AGENT_NAME,
                    "CONSULTAR_TENDENCIA_COMERCIAL",
                    toJson(Map.of(
                            "productId", item.productId(),
                            "branchId", item.branchId(),
                            "days", TREND_DAYS
                    )),
                    toJson(Map.of(
                            "trend", trend.trend(),
                            "changePct", trend.changePct(),
                            "avgDailyUnits", trend.avgDailyUnits()
                    ))
            );

            recommendations.add(buildRecommendation(item, supplier, trend, targetCoverageDays));
        }

        List<InventoryRecommendationItem> sorted = recommendations.stream()
                .sorted(recommendationComparator())
                .toList();

        NarrativeResult narrative = buildNarrative(branchId, targetCoverageDays, sorted);

        aiTraceService.recordAgentAction(
                AGENT_NAME,
                "ANALIZAR_INVENTARIO",
                toJson(Map.of(
                        "sucursalId", branchId != null ? branchId : "TODAS",
                        "diasCoberturaObjetivo", targetCoverageDays
                )),
                toJson(Map.of(
                        "totalCriticalItems", sorted.size(),
                        "commercialAgentConsulted", true,
                        "usedLlm", narrative.usedLlm(),
                        "topPriorityProduct", sorted.getFirst().productName()
                ))
        );

        return new InventoryAnalysisResponse(
                true,
                AiConstants.HUMAN_VALIDATION_LABEL,
                narrative.usedLlm(),
                branchId,
                targetCoverageDays,
                sorted.size(),
                true,
                sorted,
                narrative.summary()
        );
    }

    private static InventoryRecommendationItem buildRecommendation(
            InventoryResponse item,
            SupplierResponse supplier,
            ProductTrendPoint trend,
            int targetCoverageDays) {
        int currentStock = item.quantity();
        int minStock = item.minStock();
        BigDecimal avgDailySales = trend.avgDailyUnits();

        BigDecimal coverageDays = avgDailySales.compareTo(BigDecimal.ZERO) > 0
                ? BigDecimal.valueOf(currentStock).divide(avgDailySales, 1, RoundingMode.HALF_UP)
                : null;

        int demandTarget = avgDailySales.compareTo(BigDecimal.ZERO) > 0
                ? avgDailySales.multiply(BigDecimal.valueOf(targetCoverageDays))
                        .setScale(0, RoundingMode.CEILING)
                        .intValue()
                : 0;
        int targetStock = Math.max(minStock * 2, demandTarget);
        int baseQuantity = Math.max(1, targetStock - currentStock);
        int adjustedQuantity = adjustQuantityByTrend(baseQuantity, trend.trend());

        String priority = resolvePriority(currentStock, minStock, coverageDays);
        String justification = buildJustification(
                item, trend, coverageDays, baseQuantity, adjustedQuantity, supplier);

        return new InventoryRecommendationItem(
                item.productId(),
                item.productName(),
                item.category(),
                item.branchId(),
                item.branchName(),
                supplier.id(),
                supplier.name(),
                supplier.contact(),
                supplier.active(),
                currentStock,
                minStock,
                avgDailySales,
                coverageDays,
                priority,
                trend.trend(),
                trend.changePct(),
                baseQuantity,
                adjustedQuantity,
                justification
        );
    }

    private static int adjustQuantityByTrend(int baseQuantity, String trend) {
        if ("CRECIENTE".equals(trend)) {
            return Math.max(1, (int) Math.ceil(baseQuantity * 1.25));
        }
        if ("DECRECIENTE".equals(trend)) {
            return Math.max(1, (int) Math.floor(baseQuantity * 0.75));
        }
        return baseQuantity;
    }

    private static String resolvePriority(int currentStock, int minStock, BigDecimal coverageDays) {
        if (currentStock == 0 || (coverageDays != null && coverageDays.compareTo(CRITICAL_COVERAGE_THRESHOLD) < 0)) {
            return "CRITICA";
        }
        if ((coverageDays != null && coverageDays.compareTo(HIGH_COVERAGE_THRESHOLD) < 0)
                || currentStock <= Math.max(1, minStock / 2)) {
            return "ALTA";
        }
        return "MEDIA";
    }

    private static String buildJustification(
            InventoryResponse item,
            ProductTrendPoint trend,
            BigDecimal coverageDays,
            int baseQty,
            int adjustedQty,
            SupplierResponse supplier) {
        String stockState = item.quantity() == 0
                ? "Stock agotado (0/" + item.minStock() + ")"
                : "Stock bajo mínimo (" + item.quantity() + "/" + item.minStock() + ")";
        String coverageText = coverageDays != null
                ? "cobertura estimada de " + coverageDays + " días (" + trend.avgDailyUnits() + " uds/día)"
                : "sin ventas registradas en los últimos 30 días";
        String trendText = switch (trend.trend()) {
            case "CRECIENTE" -> "tendencia CRECIENTE (" + trend.changePct() + "%): cantidad ajustada +25% ("
                    + baseQty + " -> " + adjustedQty + ")";
            case "DECRECIENTE" -> "tendencia DECRECIENTE (" + trend.changePct() + "%): cantidad reducida -25% ("
                    + baseQty + " -> " + adjustedQty + ")";
            case "ESTABLE" -> "tendencia ESTABLE (" + trend.changePct() + "%): se mantiene base de " + adjustedQty + " uds";
            default -> "sin historial de tendencia: sugerido base de " + adjustedQty + " uds";
        };
        return stockState + " en " + item.branchName() + "; " + coverageText
                + "; " + trendText + ". Proveedor: " + supplier.name() + ".";
    }

    private static Comparator<InventoryRecommendationItem> recommendationComparator() {
        return Comparator
                .comparing((InventoryRecommendationItem r) -> r.currentStock() > 0)
                .thenComparing(r -> r.coverageDays() != null ? r.coverageDays() : NO_SALES_SORT_SENTINEL)
                .thenComparing((InventoryRecommendationItem r) -> r.minStock() - r.currentStock(), Comparator.reverseOrder())
                .thenComparing(InventoryRecommendationItem::branchId)
                .thenComparing(InventoryRecommendationItem::productId);
    }

    private NarrativeResult buildNarrative(
            Long branchId,
            int targetCoverageDays,
            List<InventoryRecommendationItem> sorted) {
        long outOfStockCount = sorted.stream().filter(r -> r.currentStock() == 0).count();
        InventoryRecommendationItem first = sorted.getFirst();
        String deterministicSummary = "Análisis de inventario ("
                + (branchId != null ? "sucursal " + first.branchName() : "todas las sucursales")
                + ", objetivo " + targetCoverageDays + " días): "
                + sorted.size() + " ítems críticos (" + outOfStockCount + " agotados). "
                + "Prioridad #1: " + first.productName() + " en " + first.branchName()
                + " (stock " + first.currentStock() + ", tendencia " + first.commercialTrend()
                + ", reposición sugerida " + first.suggestedQuantity() + " uds con " + first.supplierName() + ").";

        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("totalItemsCriticos", sorted.size());
        facts.put("agotados", outOfStockCount);
        facts.put("diasCoberturaObjetivo", targetCoverageDays);
        facts.put("top5Prioritarios", sorted.stream().limit(5).toList());

        LlmCompletionResult completion = llmClient.complete(List.of(
                LlmMessage.system(
                        "Eres el Analista de Inventario de SuperAndes. Resume las prioridades de reposición en español "
                                + "usando EXCLUSIVAMENTE las cifras entregadas, recordando que todo pedido requiere aprobación humana."),
                LlmMessage.user("Resume estas recomendaciones verificadas:\n" + toJson(facts))
        ));

        if (completion.available() && !completion.content().isBlank()) {
            return new NarrativeResult(true, completion.content().trim());
        }
        return new NarrativeResult(false, deterministicSummary);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            return String.valueOf(value);
        }
    }

    private record NarrativeResult(boolean usedLlm, String summary) {
    }
}
