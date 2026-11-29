package co.superandes.dashboard.controller;

import co.superandes.dashboard.dto.BranchSalesPoint;
import co.superandes.dashboard.dto.DailySalesPoint;
import co.superandes.dashboard.dto.DashboardKpisResponse;
import co.superandes.dashboard.dto.TopProductPoint;
import co.superandes.dashboard.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Controlador REST de solo lectura para los 8 KPIs y 3 gráficos del dashboard gerencial.
 */
@RestController
@RequestMapping("/dashboard")
@Tag(name = "Dashboard", description = "Indicadores clave (KPI) y series para gráficos gerenciales")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/kpis")
    @Operation(
            summary = "Consultar 8 KPIs gerenciales",
            description = "Calcula los 8 KPIs del MVP con definición, fórmula, periodo, fuente e interpretación.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "KPIs calculados"),
            @ApiResponse(responseCode = "400", description = "Rango de fechas inválido"),
            @ApiResponse(responseCode = "404", description = "Sucursal no encontrada")
    })
    public ResponseEntity<DashboardKpisResponse> getKpis(
            @Parameter(description = "Fecha inicial (YYYY-MM-DD, por defecto últimos 30 días)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @Parameter(description = "Fecha final inclusiva (YYYY-MM-DD, por defecto hoy)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @Parameter(description = "Filtrar por id de sucursal (opcional)")
            @RequestParam(required = false) Long sucursalId,
            @Parameter(description = "Filtrar por categoría de producto (opcional)")
            @RequestParam(required = false) String categoria) {
        return ResponseEntity.ok(dashboardService.getKpis(desde, hasta, sucursalId, categoria));
    }

    @GetMapping("/graficos/ventas-sucursal")
    @Operation(summary = "Gráfico: ventas por sucursal", description = "Serie de ventas totales y cantidad por sucursal.")
    @ApiResponse(responseCode = "200", description = "Serie obtenida")
    public ResponseEntity<List<BranchSalesPoint>> getSalesByBranch(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) String categoria) {
        return ResponseEntity.ok(dashboardService.getSalesByBranch(desde, hasta, sucursalId, categoria));
    }

    @GetMapping("/graficos/ventas-diarias")
    @Operation(summary = "Gráfico: ventas diarias", description = "Serie temporal de ventas agrupadas por día UTC.")
    @ApiResponse(responseCode = "200", description = "Serie obtenida")
    public ResponseEntity<List<DailySalesPoint>> getDailySales(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) String categoria) {
        return ResponseEntity.ok(dashboardService.getDailySales(desde, hasta, sucursalId, categoria));
    }

    @GetMapping("/graficos/top-productos")
    @Operation(summary = "Gráfico: Top 10 productos", description = "Top 10 productos por ingresos y unidades vendidas.")
    @ApiResponse(responseCode = "200", description = "Ranking obtenido")
    public ResponseEntity<List<TopProductPoint>> getTopProducts(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) String categoria) {
        return ResponseEntity.ok(dashboardService.getTopProducts(desde, hasta, sucursalId, categoria));
    }
}
