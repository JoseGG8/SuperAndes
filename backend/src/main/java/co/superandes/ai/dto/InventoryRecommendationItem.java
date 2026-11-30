package co.superandes.ai.dto;

import java.math.BigDecimal;

/**
 * Recomendación priorizada de reposición con cobertura en días y ajuste por tendencia comercial.
 */
public record InventoryRecommendationItem(
        Long productId,
        String productName,
        String category,
        Long branchId,
        String branchName,
        Long supplierId,
        String supplierName,
        String supplierContact,
        boolean supplierActive,
        int currentStock,
        int minStock,
        BigDecimal avgDailySales,
        BigDecimal coverageDays,
        String priority,
        String commercialTrend,
        BigDecimal trendChangePct,
        int baseSuggestedQuantity,
        int suggestedQuantity,
        String justification
) {
}
