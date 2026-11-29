package co.superandes.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Punto de datos para el gráfico de ventas diarias.
 */
@Schema(description = "Ventas agrupadas por día")
public record DailySalesPoint(
        @Schema(description = "Fecha UTC", example = "2026-11-28")
        LocalDate date,
        @Schema(description = "Total vendido en el día", example = "315000.00")
        BigDecimal totalSales,
        @Schema(description = "Cantidad de ventas del día", example = "7")
        long salesCount
) {
}
