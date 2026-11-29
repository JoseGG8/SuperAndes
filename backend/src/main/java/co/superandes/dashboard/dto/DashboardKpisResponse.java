package co.superandes.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

/**
 * Respuesta consolidada de los 8 KPIs del dashboard junto con los filtros aplicados.
 */
@Schema(description = "Respuesta de KPIs del dashboard gerencial")
public record DashboardKpisResponse(
        @Schema(description = "Fecha inicial aplicada (UTC)", example = "2026-10-30")
        LocalDate from,
        @Schema(description = "Fecha final aplicada (UTC)", example = "2026-11-28")
        LocalDate to,
        @Schema(description = "Filtro de sucursal aplicado (null si todas)")
        Long branchId,
        @Schema(description = "Filtro de categoría aplicado (null si todas)")
        String category,
        @Schema(description = "Listado de los 8 KPIs definidos en el MVP")
        List<KpiMetricResponse> kpis
) {
}
