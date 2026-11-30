package co.superandes;

import co.superandes.dashboard.dto.BranchSalesPoint;
import co.superandes.dashboard.dto.DailySalesPoint;
import co.superandes.dashboard.dto.DashboardKpisResponse;
import co.superandes.dashboard.dto.KpiMetricResponse;
import co.superandes.dashboard.dto.LowTurnoverProductPoint;
import co.superandes.dashboard.dto.ProductTrendPoint;
import co.superandes.dashboard.dto.TopProductPoint;
import co.superandes.dashboard.repository.DashboardRepository;
import co.superandes.dashboard.repository.DashboardRepository.DashboardFilter;
import co.superandes.dashboard.repository.DashboardRepository.DepletionStats;
import co.superandes.dashboard.repository.DashboardRepository.FulfillmentStats;
import co.superandes.dashboard.repository.DashboardRepository.ProductTrendUnits;
import co.superandes.dashboard.repository.DashboardRepository.SalesStats;
import co.superandes.dashboard.service.DashboardService;
import co.superandes.pos.dto.BranchResponse;
import co.superandes.pos.service.BranchService;
import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-11-28T18:00:00Z"), ZoneOffset.UTC);

    @Mock
    private DashboardRepository dashboardRepository;

    @Mock
    private BranchService branchService;

    private DashboardService dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardService(dashboardRepository, branchService, FIXED_CLOCK);
    }

    @Test
    void getKpisCalculatesAllEightIndicatorsWithExactFormulasAndMetadata() {
        when(branchService.getById(1L)).thenReturn(new BranchResponse(1L, "Sede Centro", "Bogotá"));
        when(dashboardRepository.fetchSalesStats(any(DashboardFilter.class)))
                .thenReturn(new SalesStats(new BigDecimal("250000.00"), 10L, new BigDecimal("175000.00")));
        when(dashboardRepository.fetchDepletionStats(1L, "Granos"))
                .thenReturn(new DepletionStats(6L, 40L));
        when(dashboardRepository.countLowTurnoverProducts(any(DashboardFilter.class), eq(5)))
                .thenReturn(6L);
        when(dashboardRepository.fetchOrderFulfillmentStats(any(DashboardFilter.class)))
                .thenReturn(new FulfillmentStats(4L, 6L));
        when(dashboardRepository.countRecurringCustomers(any(DashboardFilter.class)))
                .thenReturn(18L);
        when(dashboardRepository.fetchCurrentInventoryCostValue(1L, "Granos"))
                .thenReturn(new BigDecimal("350000.00"));

        DashboardKpisResponse response = dashboardService.getKpis(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 28), 1L, "  Granos  ");

        assertEquals("Granos", response.category());
        assertEquals(8, response.kpis().size());

        Map<String, KpiMetricResponse> byKey = response.kpis().stream()
                .collect(Collectors.toMap(KpiMetricResponse::key, Function.identity()));

        assertEquals(new BigDecimal("250000.00"), byKey.get("VENTAS_TOTALES").value());
        assertEquals(new BigDecimal("25000.00"), byKey.get("TICKET_PROMEDIO").value());
        assertEquals(new BigDecimal("30.00"), byKey.get("MARGEN_BRUTO").value());
        assertEquals(new BigDecimal("15.00"), byKey.get("NIVEL_AGOTAMIENTO").value());
        assertEquals(new BigDecimal("6"), byKey.get("BAJA_ROTACION").value());
        assertEquals(new BigDecimal("66.67"), byKey.get("CUMPLIMIENTO_PEDIDOS").value());
        assertEquals(new BigDecimal("18"), byKey.get("CLIENTES_RECURRENTES").value());
        assertEquals(new BigDecimal("0.50"), byKey.get("ROTACION_INVENTARIO").value());

        for (KpiMetricResponse kpi : response.kpis()) {
            assertFalse(kpi.definition().isBlank());
            assertFalse(kpi.formula().isBlank());
            assertFalse(kpi.period().isBlank());
            assertFalse(kpi.source().isBlank());
            assertFalse(kpi.interpretation().isBlank());
        }
    }

    @Test
    void getKpisHandlesZeroDenominatorsAndDefault30DayWindow() {
        when(dashboardRepository.fetchSalesStats(any(DashboardFilter.class)))
                .thenReturn(new SalesStats(BigDecimal.ZERO, 0L, BigDecimal.ZERO));
        when(dashboardRepository.fetchDepletionStats(null, null))
                .thenReturn(new DepletionStats(0L, 0L));
        when(dashboardRepository.countLowTurnoverProducts(any(DashboardFilter.class), eq(5)))
                .thenReturn(0L);
        when(dashboardRepository.fetchOrderFulfillmentStats(any(DashboardFilter.class)))
                .thenReturn(new FulfillmentStats(0L, 0L));
        when(dashboardRepository.countRecurringCustomers(any(DashboardFilter.class)))
                .thenReturn(0L);
        when(dashboardRepository.fetchCurrentInventoryCostValue(null, null))
                .thenReturn(BigDecimal.ZERO);

        DashboardKpisResponse response = dashboardService.getKpis(null, null, null, null);

        assertEquals(LocalDate.of(2026, 10, 30), response.from());
        assertEquals(LocalDate.of(2026, 11, 28), response.to());
        for (KpiMetricResponse kpi : response.kpis()) {
            assertEquals(0, kpi.value().compareTo(BigDecimal.ZERO));
        }
    }

    @Test
    void validatesDateOrderAndExistingBranch() {
        assertThrows(BusinessRuleException.class, () ->
                dashboardService.getKpis(LocalDate.of(2026, 11, 29), LocalDate.of(2026, 11, 28), null, null));

        when(branchService.getById(99L)).thenThrow(new ResourceNotFoundException("Sucursal no encontrada"));
        assertThrows(ResourceNotFoundException.class, () ->
                dashboardService.getDailySales(null, null, 99L, null));
    }

    @Test
    void chartMethodsDelegateToRepositoryWithResolvedFilter() {
        when(dashboardRepository.fetchSalesByBranch(any())).thenReturn(List.of(
                new BranchSalesPoint(1L, "Sede Centro", new BigDecimal("100000.00"), 10)
        ));
        when(dashboardRepository.fetchDailySales(any())).thenReturn(List.of(
                new DailySalesPoint(LocalDate.of(2026, 11, 28), new BigDecimal("100000.00"), 10)
        ));
        when(dashboardRepository.fetchTopProducts(any())).thenReturn(List.of(
                new TopProductPoint(1L, "Arroz 1kg", "Granos", 50, new BigDecimal("225000.00"))
        ));

        assertEquals(1, dashboardService.getSalesByBranch(null, null, null, null).size());
        assertEquals(1, dashboardService.getDailySales(null, null, null, null).size());
        assertEquals(1, dashboardService.getTopProducts(null, null, null, null).size());
    }

    @Test
    void trendAndLowTurnoverMethodsClassifyDemandDeterministically() {
        when(dashboardRepository.fetchProductTrendUnits(any(), any(), any(), eq(null), eq(null), eq(null)))
                .thenReturn(List.of(
                        new ProductTrendUnits(1L, "Arroz 1kg", "Granos", 30L, 15L),
                        new ProductTrendUnits(3L, "Frijol 500g", "Granos", 10L, 25L),
                        new ProductTrendUnits(4L, "Lenteja 500g", "Granos", 21L, 20L),
                        new ProductTrendUnits(8L, "Sal Marina", "Granos", 0L, 0L)
                ));

        List<ProductTrendPoint> trends = dashboardService.getProductTrends(null, 30, null, null);
        assertEquals(4, trends.size());
        assertEquals("CRECIENTE", trends.get(0).trend());
        assertEquals(new BigDecimal("100.00"), trends.get(0).changePct());
        assertEquals(new BigDecimal("1.50"), trends.get(0).avgDailyUnits());
        assertEquals("DECRECIENTE", trends.get(1).trend());
        assertEquals(new BigDecimal("-60.00"), trends.get(1).changePct());
        assertEquals("ESTABLE", trends.get(2).trend());
        assertEquals("SIN_DATOS", trends.get(3).trend());

        when(dashboardRepository.fetchLowTurnoverProducts(any(), eq(5)))
                .thenReturn(List.of(new LowTurnoverProductPoint(8L, "Sal Marina", "Granos", 2L, 285L)));
        when(dashboardRepository.fetchProductSales(any(), eq(20)))
                .thenReturn(List.of(new TopProductPoint(1L, "Arroz 1kg", "Granos", 30L, new BigDecimal("135000.00"))));

        assertEquals(1, dashboardService.getLowTurnoverProducts(null, null, null, null, null).size());
        assertEquals(1, dashboardService.getProductSales(null, null, null, null, 20).size());

        when(dashboardRepository.fetchProductTrendUnits(any(), any(), any(), eq(null), eq(null), eq(99L)))
                .thenReturn(List.of());
        assertThrows(ResourceNotFoundException.class, () -> dashboardService.getProductTrend(99L, 30, null));
    }
}
