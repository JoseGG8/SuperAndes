package co.superandes.ai.dto;

import java.util.List;

/**
 * Respuesta completa del Agente de Inventario tras consultar al Agente Comercial (F4-04, F4-05).
 */
public record InventoryAnalysisResponse(
        boolean aiGenerated,
        String disclaimer,
        boolean usedLlm,
        Long branchId,
        int targetCoverageDays,
        int totalCriticalItems,
        boolean commercialAgentConsulted,
        List<InventoryRecommendationItem> recommendations,
        String executiveSummary
) {
}
