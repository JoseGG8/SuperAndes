package co.superandes.ai.dto;

import co.superandes.dashboard.dto.BranchSalesPoint;
import co.superandes.dashboard.dto.LowTurnoverProductPoint;
import co.superandes.dashboard.dto.TopProductPoint;

import java.time.LocalDate;
import java.util.List;

/**
 * Respuesta completa del Agente Comercial con cifras verificables, acciones y marca de IA.
 */
public record CommercialAnalysisResponse(
        boolean aiGenerated,
        String disclaimer,
        boolean usedLlm,
        LocalDate from,
        LocalDate to,
        Long branchId,
        String category,
        List<BranchSalesPoint> salesByBranch,
        List<TopProductPoint> topProducts,
        List<CommercialRecommendationItem> growingProducts,
        List<CommercialRecommendationItem> decliningProducts,
        List<LowTurnoverProductPoint> lowTurnoverProducts,
        List<String> suggestedActions,
        String executiveSummary
) {
}
