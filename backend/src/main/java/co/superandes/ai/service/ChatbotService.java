package co.superandes.ai.service;

import co.superandes.ai.client.LlmClient;
import co.superandes.ai.client.LlmCompletionResult;
import co.superandes.ai.client.LlmMessage;
import co.superandes.ai.client.LlmToolCall;
import co.superandes.ai.client.LlmToolDefinition;
import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.ChatbotAnswerResponse;
import co.superandes.ai.dto.ChatbotQuestionRequest;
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
import co.superandes.shared.exception.BusinessRuleException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Chatbot en lenguaje natural con function calling sobre servicios reales del ERP y respaldo determinista (F4-07).
 */
@Service
public class ChatbotService {

    static final String TOOL_TOP_PRODUCTS = "productosMasVendidos";
    static final String TOOL_STOCKOUT_RISK = "riesgoAgotamiento";
    static final String TOOL_LOWEST_BRANCH = "sucursalMenoresVentas";
    static final String TOOL_PENDING_ORDERS = "proveedoresPedidosPendientes";
    static final String TOOL_KPIS = "consultarKpis";
    static final String TOOL_LOW_TURNOVER = "productosBajaRotacion";

    private static final String NO_INFO_MESSAGE =
            "No tengo información suficiente en los datos de SuperAndes para responder esa pregunta. "
                    + "Puedo responder sobre KPIs, ventas por sucursal, productos más vendidos, riesgo de agotamiento, "
                    + "baja rotación y pedidos pendientes a proveedores.";
    private static final int MAX_TOOL_CALLS = 6;
    private static final List<LlmToolDefinition> TOOL_DEFINITIONS = buildToolDefinitions();

    private final DashboardService dashboardService;
    private final InventoryService inventoryService;
    private final PurchaseOrderService purchaseOrderService;
    private final LlmClient llmClient;
    private final AiTraceService aiTraceService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Autowired
    public ChatbotService(
            DashboardService dashboardService,
            InventoryService inventoryService,
            PurchaseOrderService purchaseOrderService,
            LlmClient llmClient,
            AiTraceService aiTraceService,
            ObjectMapper objectMapper) {
        this(dashboardService, inventoryService, purchaseOrderService,
                llmClient, aiTraceService, objectMapper, Clock.systemUTC());
    }

    public ChatbotService(
            DashboardService dashboardService,
            InventoryService inventoryService,
            PurchaseOrderService purchaseOrderService,
            LlmClient llmClient,
            AiTraceService aiTraceService,
            ObjectMapper objectMapper,
            Clock clock) {
        this.dashboardService = dashboardService;
        this.inventoryService = inventoryService;
        this.purchaseOrderService = purchaseOrderService;
        this.llmClient = llmClient;
        this.aiTraceService = aiTraceService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public ChatbotAnswerResponse ask(ChatbotQuestionRequest request, Long userId) {
        if (request == null || request.pregunta() == null || request.pregunta().isBlank()) {
            throw new BusinessRuleException("La pregunta es obligatoria");
        }
        if (userId == null || userId <= 0) {
            throw new BusinessRuleException("Se requiere un usuario autenticado para consultar el chatbot");
        }

        String question = request.pregunta().trim();
        LocalDate resolvedTo = request.hasta() != null ? request.hasta() : LocalDate.now(clock);
        LocalDate resolvedFrom = request.desde() != null ? request.desde() : resolvedTo.minusDays(29);
        if (resolvedFrom.isAfter(resolvedTo)) {
            throw new BusinessRuleException("La fecha 'desde' no puede ser posterior a 'hasta'");
        }

        FilterContext defaults = new FilterContext(
                resolvedFrom,
                resolvedTo,
                request.sucursalId(),
                normalizeBlank(request.categoria())
        );

        AnswerPlan plan = resolveAnswer(question, defaults);

        aiTraceService.recordChatInteraction(
                userId,
                question,
                plan.answer(),
                String.join(",", plan.toolsUsed())
        );

        return new ChatbotAnswerResponse(
                true,
                AiConstants.HUMAN_VALIDATION_LABEL,
                plan.usedLlm(),
                plan.hasEnoughInformation(),
                plan.toolsUsed(),
                plan.answer(),
                plan.dataSnapshot()
        );
    }

    private AnswerPlan resolveAnswer(String question, FilterContext defaults) {
        LlmMessage systemPrompt = LlmMessage.system(
                "Eres el asistente gerencial de SuperAndes. "
                        + "Para responder preguntas sobre ventas, KPIs, inventario, sucursales, baja rotación o proveedores, "
                        + "DEBES llamar a las herramientas disponibles. Nunca inventes cifras. "
                        + "Si la pregunta está fuera del dominio de SuperAndes o las herramientas no devuelven datos suficientes, "
                        + "responde claramente que no tienes información suficiente. "
                        + "Contexto por defecto de fechas: desde=" + defaults.from() + ", hasta=" + defaults.to()
                        + (defaults.branchId() != null ? ", sucursalId=" + defaults.branchId() : "")
                        + (defaults.category() != null ? ", categoria=" + defaults.category() : "")
        );
        LlmMessage userMessage = LlmMessage.user(question);

        LlmCompletionResult firstTurn = llmClient.complete(List.of(systemPrompt, userMessage), TOOL_DEFINITIONS);

        if (firstTurn.available() && firstTurn.hasToolCalls()) {
            return executeLlmToolPlan(systemPrompt, userMessage, firstTurn, defaults);
        }

        List<String> matchedTools = detectIntentTools(question);
        if (matchedTools.isEmpty()) {
            return new AnswerPlan(false, false, List.of(), NO_INFO_MESSAGE, Map.of());
        }

        Map<String, Object> snapshot = new LinkedHashMap<>();
        List<String> executedNames = new ArrayList<>();
        for (String toolName : matchedTools) {
            Object data = invokeTool(toolName, defaults);
            snapshot.put(toolName, data);
            executedNames.add(toolName);
        }

        boolean hasData = hasUsefulData(snapshot);
        String deterministicAnswer = buildDeterministicAnswer(executedNames, snapshot, hasData);

        if (firstTurn.available() && hasData) {
            LlmCompletionResult worded = llmClient.complete(List.of(
                    LlmMessage.system(
                            "Redacta una respuesta breve y clara en español usando EXCLUSIVAMENTE los datos reales del JSON. "
                                    + "No inventes cifras adicionales."),
                    LlmMessage.user("Pregunta: " + question + "\nDatos verificados:\n" + toJson(snapshot))
            ));
            if (worded.available() && !worded.content().isBlank()) {
                return new AnswerPlan(true, true, executedNames, worded.content().trim(), snapshot);
            }
        }

        return new AnswerPlan(false, hasData, executedNames, deterministicAnswer, snapshot);
    }

    private AnswerPlan executeLlmToolPlan(
            LlmMessage systemPrompt,
            LlmMessage userMessage,
            LlmCompletionResult firstTurn,
            FilterContext defaults) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        List<String> toolsUsed = new ArrayList<>();
        List<LlmMessage> conversation = new ArrayList<>();
        conversation.add(systemPrompt);
        conversation.add(userMessage);
        conversation.add(LlmMessage.assistantToolCalls(firstTurn.content(), firstTurn.toolCalls()));

        int count = 0;
        for (LlmToolCall call : firstTurn.toolCalls()) {
            if (count >= MAX_TOOL_CALLS) {
                break;
            }
            if (!isKnownTool(call.name())) {
                continue;
            }
            count++;
            FilterContext toolFilter = mergeToolArguments(call.argumentsJson(), defaults);
            Object data = invokeTool(call.name(), toolFilter);
            snapshot.put(call.name(), data);
            if (!toolsUsed.contains(call.name())) {
                toolsUsed.add(call.name());
            }
            conversation.add(LlmMessage.toolResult(call.id(), toJson(data)));
        }

        if (toolsUsed.isEmpty()) {
            return new AnswerPlan(false, false, List.of(), NO_INFO_MESSAGE, Map.of());
        }

        boolean hasData = hasUsefulData(snapshot);
        String deterministicAnswer = buildDeterministicAnswer(toolsUsed, snapshot, hasData);

        LlmCompletionResult secondTurn = llmClient.complete(conversation);
        if (secondTurn.available() && !secondTurn.content().isBlank() && hasData) {
            return new AnswerPlan(true, true, toolsUsed, secondTurn.content().trim(), snapshot);
        }
        return new AnswerPlan(false, hasData, toolsUsed, deterministicAnswer, snapshot);
    }

    private Object invokeTool(String toolName, FilterContext filter) {
        return switch (toolName) {
            case TOOL_TOP_PRODUCTS ->
                    dashboardService.getTopProducts(filter.from(), filter.to(), filter.branchId(), filter.category());
            case TOOL_STOCKOUT_RISK ->
                    inventoryService.listCritical(filter.branchId());
            case TOOL_LOWEST_BRANCH ->
                    dashboardService.getSalesByBranch(filter.from(), filter.to(), filter.branchId(), filter.category())
                            .stream()
                            .sorted(Comparator.comparing(BranchSalesPoint::totalSales)
                                    .thenComparing(BranchSalesPoint::salesCount)
                                    .thenComparing(BranchSalesPoint::branchId))
                            .toList();
            case TOOL_PENDING_ORDERS ->
                    purchaseOrderService.list(PurchaseOrderStatus.PENDIENTE, filter.branchId(), null);
            case TOOL_KPIS ->
                    dashboardService.getKpis(filter.from(), filter.to(), filter.branchId(), filter.category());
            case TOOL_LOW_TURNOVER ->
                    dashboardService.getLowTurnoverProducts(
                            filter.from(), filter.to(), filter.branchId(), filter.category(),
                            DashboardService.DEFAULT_LOW_TURNOVER_THRESHOLD);
            default -> throw new BusinessRuleException("Herramienta de chatbot no soportada: " + toolName);
        };
    }

    static List<String> detectIntentTools(String rawQuestion) {
        String text = normalizeForIntent(rawQuestion);
        Set<String> tools = new LinkedHashSet<>();

        if (containsAny(text, "agot", "sin stock", "stock bajo", "bajo minimo", "inventario", "reponer", "desabast")) {
            tools.add(TOOL_STOCKOUT_RISK);
        }
        if (containsAny(text, "menos vend", "menor venta", "peor sucursal", "sucursal con men", "ventas por sucursal", "sucursales")) {
            tools.add(TOOL_LOWEST_BRANCH);
        }
        if (containsAny(text, "mas vend", "top producto", "productos estrella", "mas vendidos", "top 10")) {
            tools.add(TOOL_TOP_PRODUCTS);
        }
        if (containsAny(text, "baja rotacion", "rotan poco", "poca rotacion", "estancad", "sin movimiento")) {
            tools.add(TOOL_LOW_TURNOVER);
        }
        if (containsAny(text, "proveedor", "pedido pendiente", "pedidos pendientes", "ordenes pendientes")) {
            tools.add(TOOL_PENDING_ORDERS);
        }
        if (containsAny(text, "kpi", "indicador", "ventas totales", "ticket promedio", "margen", "cumplimiento",
                "clientes recurrentes", "rotacion de inventario", "nivel de agotamiento")) {
            tools.add(TOOL_KPIS);
        }

        return List.copyOf(tools);
    }

    private static boolean hasUsefulData(Map<String, Object> snapshot) {
        for (Map.Entry<String, Object> entry : snapshot.entrySet()) {
            Object val = entry.getValue();
            if (val instanceof DashboardKpisResponse kpis) {
                boolean hasAnyNonZero = kpis.kpis().stream()
                        .anyMatch(k -> k.value() != null && k.value().compareTo(BigDecimal.ZERO) > 0);
                if (hasAnyNonZero) {
                    return true;
                }
            } else if (val instanceof List<?> list) {
                if (TOOL_STOCKOUT_RISK.equals(entry.getKey())
                        || TOOL_PENDING_ORDERS.equals(entry.getKey())
                        || TOOL_LOW_TURNOVER.equals(entry.getKey())) {
                    return true;
                }
                if (!list.isEmpty()) {
                    if (TOOL_LOWEST_BRANCH.equals(entry.getKey())) {
                        boolean anySales = list.stream()
                                .filter(BranchSalesPoint.class::isInstance)
                                .map(BranchSalesPoint.class::cast)
                                .anyMatch(b -> b.salesCount() > 0);
                        if (anySales) {
                            return true;
                        }
                    } else {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static String buildDeterministicAnswer(
            List<String> toolsUsed,
            Map<String, Object> snapshot,
            boolean hasData) {
        if (!hasData) {
            return "No hay datos registrados para los filtros o periodo consultados.";
        }
        List<String> parts = new ArrayList<>();
        for (String tool : toolsUsed) {
            Object data = snapshot.get(tool);
            switch (tool) {
                case TOOL_TOP_PRODUCTS -> parts.add(formatTopProducts((List<TopProductPoint>) data));
                case TOOL_STOCKOUT_RISK -> parts.add(formatStockoutRisk((List<InventoryResponse>) data));
                case TOOL_LOWEST_BRANCH -> parts.add(formatLowestBranch((List<BranchSalesPoint>) data));
                case TOOL_PENDING_ORDERS -> parts.add(formatPendingOrders((List<PurchaseOrderResponse>) data));
                case TOOL_LOW_TURNOVER -> parts.add(formatLowTurnover((List<LowTurnoverProductPoint>) data));
                case TOOL_KPIS -> parts.add(formatKpis((DashboardKpisResponse) data));
                default -> { }
            }
        }
        return String.join(" ", parts);
    }

    private static String formatTopProducts(List<TopProductPoint> top) {
        if (top == null || top.isEmpty()) {
            return "No hay productos vendidos en el periodo.";
        }
        TopProductPoint leader = top.getFirst();
        StringBuilder sb = new StringBuilder("Productos más vendidos: #1 ")
                .append(leader.productName()).append(" (").append(leader.unitsSold())
                .append(" uds, ").append(leader.totalRevenue()).append(" COP)");
        if (top.size() > 1) {
            TopProductPoint second = top.get(1);
            sb.append("; #2 ").append(second.productName())
                    .append(" (").append(second.unitsSold()).append(" uds)");
        }
        sb.append(".");
        return sb.toString();
    }

    private static String formatStockoutRisk(List<InventoryResponse> critical) {
        if (critical == null || critical.isEmpty()) {
            return "No hay productos agotados ni por debajo del stock mínimo en este momento.";
        }
        long outOfStock = critical.stream().filter(i -> i.quantity() == 0).count();
        InventoryResponse first = critical.getFirst();
        return "Riesgo de agotamiento: " + critical.size() + " ítems críticos (" + outOfStock
                + " agotados). Prioridad inicial: " + first.productName() + " en " + first.branchName()
                + " (stock " + first.quantity() + "/" + first.minStock() + ").";
    }

    private static String formatLowestBranch(List<BranchSalesPoint> branches) {
        if (branches == null || branches.isEmpty()) {
            return "No hay sucursales con datos de ventas en el periodo.";
        }
        BranchSalesPoint lowest = branches.getFirst();
        return "Sucursal con menores ventas: " + lowest.branchName()
                + " (" + lowest.totalSales() + " COP en " + lowest.salesCount() + " ventas).";
    }

    private static String formatPendingOrders(List<PurchaseOrderResponse> orders) {
        if (orders == null || orders.isEmpty()) {
            return "No hay pedidos de compra en estado PENDIENTE.";
        }
        List<String> supplierNames = orders.stream()
                .map(PurchaseOrderResponse::supplierName)
                .distinct()
                .toList();
        return "Pedidos pendientes: " + orders.size() + " orden(es) con proveedor(es): "
                + String.join(", ", supplierNames) + ".";
    }

    private static String formatLowTurnover(List<LowTurnoverProductPoint> lowTurnover) {
        if (lowTurnover == null || lowTurnover.isEmpty()) {
            return "No se detectaron productos de baja rotación en los últimos 30 días.";
        }
        LowTurnoverProductPoint first = lowTurnover.getFirst();
        return "Productos de baja rotación: " + lowTurnover.size()
                + " (ej. " + first.productName() + ", " + first.unitsSold() + " uds vendidas y "
                + first.totalStock() + " uds en stock).";
    }

    private static String formatKpis(DashboardKpisResponse kpis) {
        List<String> items = new ArrayList<>();
        for (KpiMetricResponse metric : kpis.kpis()) {
            items.add(metric.name() + ": " + metric.value() + " " + metric.unit());
        }
        return "KPIs (" + kpis.from() + " a " + kpis.to() + "): " + String.join("; ", items) + ".";
    }

    private FilterContext mergeToolArguments(String rawArgsJson, FilterContext defaults) {
        if (rawArgsJson == null || rawArgsJson.isBlank()) {
            return defaults;
        }
        try {
            JsonNode node = objectMapper.readTree(rawArgsJson);
            LocalDate from = parseDateOrDefault(node.path("desde"), defaults.from());
            LocalDate to = parseDateOrDefault(node.path("hasta"), defaults.to());
            if (from.isAfter(to)) {
                from = defaults.from();
                to = defaults.to();
            }
            Long branchId = node.path("sucursalId").canConvertToLong()
                    ? node.path("sucursalId").asLong()
                    : defaults.branchId();
            String category = node.path("categoria").isString()
                    ? normalizeBlank(node.path("categoria").asString(""))
                    : defaults.category();
            return new FilterContext(from, to, branchId, category);
        } catch (JacksonException ex) {
            return defaults;
        }
    }

    private static LocalDate parseDateOrDefault(JsonNode node, LocalDate fallback) {
        if (!node.isString()) {
            return fallback;
        }
        String raw = node.asString("").trim();
        if (raw.isBlank()) {
            return fallback;
        }
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException ex) {
            return fallback;
        }
    }

    private static boolean isKnownTool(String name) {
        return TOOL_TOP_PRODUCTS.equals(name)
                || TOOL_STOCKOUT_RISK.equals(name)
                || TOOL_LOWEST_BRANCH.equals(name)
                || TOOL_PENDING_ORDERS.equals(name)
                || TOOL_KPIS.equals(name)
                || TOOL_LOW_TURNOVER.equals(name);
    }

    private static boolean containsAny(String normalizedText, String... keywords) {
        for (String kw : keywords) {
            if (normalizedText.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeForIntent(String raw) {
        String decomposed = Normalizer.normalize(raw.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "");
    }

    private static String normalizeBlank(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            return String.valueOf(value);
        }
    }

    private static List<LlmToolDefinition> buildToolDefinitions() {
        Map<String, Object> dateBranchCategorySchema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "desde", Map.of("type", "string", "description", "Fecha inicial YYYY-MM-DD"),
                        "hasta", Map.of("type", "string", "description", "Fecha final YYYY-MM-DD"),
                        "sucursalId", Map.of("type", "integer", "description", "ID opcional de sucursal"),
                        "categoria", Map.of("type", "string", "description", "Categoría opcional")
                )
        );
        Map<String, Object> branchOnlySchema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "sucursalId", Map.of("type", "integer", "description", "ID opcional de sucursal")
                )
        );
        return List.of(
                new LlmToolDefinition(TOOL_TOP_PRODUCTS, "Obtiene los productos más vendidos por ingresos y unidades.", dateBranchCategorySchema),
                new LlmToolDefinition(TOOL_STOCKOUT_RISK, "Lista productos activos con stock 0 o por debajo del mínimo.", branchOnlySchema),
                new LlmToolDefinition(TOOL_LOWEST_BRANCH, "Lista ventas por sucursal ordenadas de menor a mayor.", dateBranchCategorySchema),
                new LlmToolDefinition(TOOL_PENDING_ORDERS, "Lista pedidos de compra PENDIENTE con su proveedor.", branchOnlySchema),
                new LlmToolDefinition(TOOL_KPIS, "Calcula los 8 KPIs gerenciales del dashboard.", dateBranchCategorySchema),
                new LlmToolDefinition(TOOL_LOW_TURNOVER, "Lista productos de baja rotación en los últimos 30 días.", dateBranchCategorySchema)
        );
    }

    private record FilterContext(LocalDate from, LocalDate to, Long branchId, String category) {
    }

    private record AnswerPlan(
            boolean usedLlm,
            boolean hasEnoughInformation,
            List<String> toolsUsed,
            String answer,
            Map<String, Object> dataSnapshot
    ) {
    }
}
