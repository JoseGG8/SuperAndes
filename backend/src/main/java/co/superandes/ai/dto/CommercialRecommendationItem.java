package co.superandes.ai.dto;

import java.math.BigDecimal;

/**
 * Detalle comercial por producto con tendencia calculada y acción sugerida.
 */
public record CommercialRecommendationItem(
        Long productId,
        String productName,
        String category,
        long recentUnits,
        long previousUnits,
        BigDecimal changePct,
        String trend,
        BigDecimal avgDailyUnits,
        String suggestedAction
) {
}
