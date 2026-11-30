package co.superandes.dashboard.dto;

import java.math.BigDecimal;

/**
 * Tendencia determinista de ventas de un producto comparando mitad reciente vs mitad previa del periodo.
 */
public record ProductTrendPoint(
        Long productId,
        String productName,
        String category,
        long recentUnits,
        long previousUnits,
        BigDecimal changePct,
        String trend,
        BigDecimal avgDailyUnits
) {
}
