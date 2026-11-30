package co.superandes.ai.service;

import co.superandes.ai.client.LlmClient;
import co.superandes.ai.client.LlmCompletionResult;
import co.superandes.ai.client.LlmMessage;
import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.CommercialAnalysisRequest;
import co.superandes.ai.dto.CommercialAnalysisResponse;
import co.superandes.ai.dto.CommercialRecommendationItem;
import co.superandes.dashboard.dto.BranchSalesPoint;
import co.superandes.dashboard.dto.LowTurnoverProductPoint;
import co.superandes.dashboard.dto.ProductTrendPoint;
import co.superandes.dashboard.dto.TopProductPoint;
import co.superandes.dashboard.service.DashboardService;
import co.superandes.shared.exception.BusinessRuleException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Agente Comercial (F4-03): combina consultas deterministas del dashboard con redacción LLM
 * y respaldo determinista automático sin inventar cifras.
 */
@Service
public class CommercialAgentService {

    public static final String AGENT_NAME = "COMERCIAL";
    private static final int DEFAULT_TREND_DAYS = 30;
    private static final int TOP_LIMIT = 10;

    private final DashboardService dashboardService;
    private final LlmClient llmClient;
    private final AiTraceService aiTraceService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Autowired
    public CommercialAgentService(
            DashboardService dashboardService,
            LlmClient llmClient,
            AiTraceService aiTraceService,
            ObjectMapper objectMapper) {
        this(dashboardService, llmClient, aiTraceService, objectMapper, Clock.systemUTC());
    }

    public CommercialAgentService(
            DashboardService dashboardService,
            LlmClient llmClient,
            AiTraceService aiTraceService,
            ObjectMapper objectMapper,
            Clock clock) {
        this.dashboardService = dashboardService;
        this.llmClient = llmClient;
        this.aiTraceService = aiTraceService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public List<BranchSalesPoint> ventasPorSucursal(
            LocalDate from, LocalDate to, Long branchId, String category) {
        return dashboardService.getSalesByBranch(from, to, branchId, category);
    }

    public List<TopProductPoint> ventasPorProducto(
            LocalDate from, LocalDate to, Long branchId, String category, int limit) {
        return dashboardService.getProductSales(from, to, branchId, category, limit);
    }

    public ProductTrendPoint tendencia(Long productId, int days, Long branchId) {
        return dashboardService.getProductTrend(productId, days, branchId);
    }

    public List<LowTurnoverProductPoint> bajaRotacion(
            LocalDate from, LocalDate to, Long branchId, String category, Integer threshold) {
        return dashboardService.getLowTurnoverProducts(from, to, branchId, category, threshold);
    }

    public CommercialAnalysisResponse analyze(CommercialAnalysisRequest request) {
        CommercialAnalysisRequest safeReq = request != null
                ? request
                : new CommercialAnalysisRequest(null, null, null, null, null, null);

        LocalDate resolvedTo = safeReq.hasta() != null ? safeReq.hasta() : LocalDate.now(clock);
        LocalDate resolvedFrom = safeReq.desde() != null ? safeReq.desde() : resolvedTo.minusDays(29);
        if (resolvedFrom.isAfter(resolvedTo)) {
            throw new BusinessRuleException("La fecha 'desde' no puede ser posterior a 'hasta'");
        }

        int trendDays = safeReq.diasTendencia() != null ? safeReq.diasTendencia() : DEFAULT_TREND_DAYS;
        int lowTurnoverThreshold = safeReq.umbralBajaRotacion() != null
                ? safeReq.umbralBajaRotacion()
                : DashboardService.DEFAULT_LOW_TURNOVER_THRESHOLD;
        Long branchId = safeReq.sucursalId();
        String category = normalizeBlank(safeReq.categoria());

        List<BranchSalesPoint> salesByBranch = ventasPorSucursal(resolvedFrom, resolvedTo, branchId, category);
        List<TopProductPoint> topProducts = ventasPorProducto(resolvedFrom, resolvedTo, branchId, category, TOP_LIMIT);
        List<ProductTrendPoint> allTrends = dashboardService.getProductTrends(
                resolvedTo, trendDays, branchId, category);
        List<LowTurnoverProductPoint> lowTurnover = bajaRotacion(
                resolvedFrom, resolvedTo, branchId, category, lowTurnoverThreshold);

        List<CommercialRecommendationItem> growingProducts = allTrends.stream()
                .filter(item -> "CRECIENTE".equals(item.trend()))
                .sorted(Comparator.comparing(ProductTrendPoint::changePct).reversed()
                        .thenComparing(ProductTrendPoint::recentUnits, Comparator.reverseOrder()))
                .limit(TOP_LIMIT)
                .map(CommercialAgentService::toGrowingItem)
                .toList();

        List<CommercialRecommendationItem> decliningProducts = allTrends.stream()
                .filter(item -> "DECRECIENTE".equals(item.trend()))
                .sorted(Comparator.comparing(ProductTrendPoint::changePct)
                        .thenComparing(ProductTrendPoint::previousUnits, Comparator.reverseOrder()))
                .limit(TOP_LIMIT)
                .map(CommercialAgentService::toDecliningItem)
                .toList();

        boolean hasSales = salesByBranch.stream().anyMatch(b -> b.salesCount() > 0);
        List<String> suggestedActions = buildActions(hasSales, growingProducts, decliningProducts, lowTurnover);

        NarrativeResult narrative = hasSales
                ? buildNarrative(resolvedFrom, resolvedTo, salesByBranch, topProducts,
                        growingProducts, decliningProducts, lowTurnover)
                : new NarrativeResult(false,
                        "No hay información suficiente de ventas en el periodo y alcance seleccionados para emitir un análisis comercial.");

        CommercialAnalysisResponse response = new CommercialAnalysisResponse(
                true,
                AiConstants.HUMAN_VALIDATION_LABEL,
                narrative.usedLlm(),
                resolvedFrom,
                resolvedTo,
                branchId,
                category,
                salesByBranch,
                topProducts,
                growingProducts,
                decliningProducts,
                lowTurnover,
                suggestedActions,
                narrative.summary()
        );

        aiTraceService.recordAgentAction(
                AGENT_NAME,
                "ANALIZAR_COMERCIAL",
                toJson(Map.of(
                        "desde", resolvedFrom.toString(),
                        "hasta", resolvedTo.toString(),
                        "sucursalId", branchId != null ? branchId : "TODAS",
                        "categoria", category != null ? category : "TODAS"
                )),
                toJson(Map.of(
                        "usedLlm", narrative.usedLlm(),
                        "growingCount", growingProducts.size(),
                        "decliningCount", decliningProducts.size(),
                        "lowTurnoverCount", lowTurnover.size(),
                        "topProduct", topProducts.isEmpty() ? "NINGUNO" : topProducts.getFirst().productName()
                ))
        );

        return response;
    }

    private NarrativeResult buildNarrative(
            LocalDate from,
            LocalDate to,
            List<BranchSalesPoint> salesByBranch,
            List<TopProductPoint> topProducts,
            List<CommercialRecommendationItem> growing,
            List<CommercialRecommendationItem> declining,
            List<LowTurnoverProductPoint> lowTurnover) {
        String deterministicSummary = buildDeterministicSummary(
                from, to, salesByBranch, topProducts, growing, declining, lowTurnover);

        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("periodo", from + " a " + to);
        facts.put("ventasPorSucursal", salesByBranch);
        facts.put("top3Productos", topProducts.stream().limit(3).toList());
        facts.put("productosCrecientes", growing.stream().limit(5).toList());
        facts.put("productosDecrecientes", declining.stream().limit(5).toList());
        facts.put("bajaRotacionCount", lowTurnover.size());
        facts.put("bajaRotacionMuestra", lowTurnover.stream().limit(5).toList());

        LlmCompletionResult completion = llmClient.complete(List.of(
                LlmMessage.system(
                        "Eres el Analista Comercial de SuperAndes. Redacta un resumen ejecutivo breve en español "
                                + "usando EXCLUSIVAMENTE las cifras del JSON entregado. No inventes números ni productos."),
                LlmMessage.user("Resume estos hallazgos comerciales verificados:\n" + toJson(facts))
        ));

        if (completion.available() && !completion.content().isBlank()) {
            return new NarrativeResult(true, completion.content().trim());
        }
        return new NarrativeResult(false, deterministicSummary);
    }

    private static String buildDeterministicSummary(
            LocalDate from,
            LocalDate to,
            List<BranchSalesPoint> salesByBranch,
            List<TopProductPoint> topProducts,
            List<CommercialRecommendationItem> growing,
            List<CommercialRecommendationItem> declining,
            List<LowTurnoverProductPoint> lowTurnover) {
        BigDecimal totalSales = salesByBranch.stream()
                .map(BranchSalesPoint::totalSales)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long totalCount = salesByBranch.stream().mapToLong(BranchSalesPoint::salesCount).sum();

        StringBuilder sb = new StringBuilder();
        sb.append("Análisis comercial del ").append(from).append(" al ").append(to)
                .append(": ").append(totalCount).append(" ventas por ")
                .append(totalSales).append(" COP.");
        if (!salesByBranch.isEmpty()) {
            BranchSalesPoint leader = salesByBranch.getFirst();
            sb.append(" Sucursal líder: ").append(leader.branchName())
                    .append(" (").append(leader.totalSales()).append(" COP).");
        }
        if (!topProducts.isEmpty()) {
            TopProductPoint top = topProducts.getFirst();
            sb.append(" Producto líder: ").append(top.productName())
                    .append(" (").append(top.unitsSold()).append(" uds).");
        }
        sb.append(" Tendencias: ").append(growing.size()).append(" productos en crecimiento, ")
                .append(declining.size()).append(" en descenso y ")
                .append(lowTurnover.size()).append(" de baja rotación.");
        return sb.toString();
    }

    private static List<String> buildActions(
            boolean hasSales,
            List<CommercialRecommendationItem> growing,
            List<CommercialRecommendationItem> declining,
            List<LowTurnoverProductPoint> lowTurnover) {
        if (!hasSales) {
            return List.of("No hay ventas suficientes en el alcance elegido; amplía el rango de fechas o quita filtros.");
        }
        List<String> actions = new ArrayList<>();
        if (!growing.isEmpty()) {
            CommercialRecommendationItem topGrow = growing.getFirst();
            actions.add("Priorizar exhibición y cobertura de stock en " + topGrow.productName()
                    + " (crecimiento +" + topGrow.changePct() + "%).");
        }
        if (!declining.isEmpty()) {
            CommercialRecommendationItem topDecline = declining.getFirst();
            actions.add("Evaluar ajuste promocional o combo para " + topDecline.productName()
                    + " (caída " + topDecline.changePct() + "%).");
        }
        if (!lowTurnover.isEmpty()) {
            LowTurnoverProductPoint stagnant = lowTurnover.getFirst();
            actions.add("Reducir compras futuras y aplicar descuento rotativo en " + lowTurnover.size()
                    + " productos de baja rotación (ej. " + stagnant.productName()
                    + ", stock actual " + stagnant.totalStock() + " uds).");
        }
        if (actions.isEmpty()) {
            actions.add("Mantener surtido actual; la demanda se comporta de manera estable en el periodo.");
        }
        return actions;
    }

    private static CommercialRecommendationItem toGrowingItem(ProductTrendPoint point) {
        return new CommercialRecommendationItem(
                point.productId(), point.productName(), point.category(),
                point.recentUnits(), point.previousUnits(), point.changePct(), point.trend(), point.avgDailyUnits(),
                "Asegurar reposición prioritaria por aceleración de demanda"
        );
    }

    private static CommercialRecommendationItem toDecliningItem(ProductTrendPoint point) {
        return new CommercialRecommendationItem(
                point.productId(), point.productName(), point.category(),
                point.recentUnits(), point.previousUnits(), point.changePct(), point.trend(), point.avgDailyUnits(),
                "Activar promoción o moderar volumen de reposición"
        );
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            return String.valueOf(value);
        }
    }

    private static String normalizeBlank(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private record NarrativeResult(boolean usedLlm, String summary) {
    }
}
