package co.superandes.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Representación de un indicador clave de desempeño (KPI) con su ficha técnica e interpretación.
 */
@Schema(description = "KPI del dashboard gerencial")
public record KpiMetricResponse(
        @Schema(description = "Identificador único del KPI", example = "VENTAS_TOTALES")
        String key,
        @Schema(description = "Nombre legible del KPI", example = "Ventas totales")
        String name,
        @Schema(description = "Valor calculado", example = "12540000.00")
        BigDecimal value,
        @Schema(description = "Unidad de medida", example = "COP")
        String unit,
        @Schema(description = "Definición del indicador")
        String definition,
        @Schema(description = "Fórmula de cálculo")
        String formula,
        @Schema(description = "Periodo evaluado", example = "2026-10-30 a 2026-11-28")
        String period,
        @Schema(description = "Tablas fuente del cálculo", example = "venta")
        String source,
        @Schema(description = "Interpretación contextual del resultado")
        String interpretation
) {
}
