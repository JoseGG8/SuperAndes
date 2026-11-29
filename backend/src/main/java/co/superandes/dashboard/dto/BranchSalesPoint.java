package co.superandes.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Punto de datos para el gráfico de ventas por sucursal.
 */
@Schema(description = "Ventas consolidadas por sucursal")
public record BranchSalesPoint(
        @Schema(description = "Identificador de la sucursal", example = "1")
        Long branchId,
        @Schema(description = "Nombre de la sucursal", example = "Sede Centro")
        String branchName,
        @Schema(description = "Total vendido en COP", example = "4200000.00")
        BigDecimal totalSales,
        @Schema(description = "Número de ventas", example = "135")
        long salesCount
) {
}
