package co.superandes;

import co.superandes.dashboard.dto.BranchSalesPoint;
import co.superandes.dashboard.dto.DailySalesPoint;
import co.superandes.dashboard.dto.DashboardKpisResponse;
import co.superandes.dashboard.dto.KpiMetricResponse;
import co.superandes.dashboard.dto.LowTurnoverProductPoint;
import co.superandes.dashboard.dto.ProductTrendPoint;
import co.superandes.dashboard.dto.TopProductPoint;
import co.superandes.dashboard.service.DashboardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * F3-05: Verifica los 8 KPIs y los 3 gráficos contra los datos semilla deterministas de Flyway V2.
 */
@SpringBootTest
class DashboardSeedKpiTest {

    private final DashboardService dashboardService;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    DashboardSeedKpiTest(DashboardService dashboardService, JdbcTemplate jdbcTemplate) {
        this.dashboardService = dashboardService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Test
    void eightKpisMatchExpectedManualCalculationsForThirtyDayWindow() {
        LocalDate seedToday = seedReferenceDate();
        DashboardKpisResponse response = dashboardService.getKpis(
                seedToday.minusDays(29), seedToday, null, null);

        assertKpiValues(response, Map.of(
                "VENTAS_TOTALES", new BigDecimal("7987500.00"),
                "TICKET_PROMEDIO", new BigDecimal("38035.71"),
                "MARGEN_BRUTO", new BigDecimal("30.46"),
                "NIVEL_AGOTAMIENTO", new BigDecimal("15.00"),
                "BAJA_ROTACION", new BigDecimal("6"),
                "CUMPLIMIENTO_PEDIDOS", new BigDecimal("60.00"),
                "CLIENTES_RECURRENTES", new BigDecimal("25"),
                "ROTACION_INVENTARIO", new BigDecimal("0.16")
        ));
    }

    @Test
    void eightKpisMatchExpectedManualCalculationsForFullSeedWindow() {
        LocalDate seedToday = seedReferenceDate();
        DashboardKpisResponse response = dashboardService.getKpis(
                seedToday.minusDays(59), seedToday, null, null);

        assertKpiValues(response, Map.of(
                "VENTAS_TOTALES", new BigDecimal("13198000.00"),
                "TICKET_PROMEDIO", new BigDecimal("32995.00"),
                "MARGEN_BRUTO", new BigDecimal("30.54"),
                "NIVEL_AGOTAMIENTO", new BigDecimal("15.00"),
                "BAJA_ROTACION", new BigDecimal("6"),
                "CUMPLIMIENTO_PEDIDOS", new BigDecimal("66.67"),
                "CLIENTES_RECURRENTES", new BigDecimal("25"),
                "ROTACION_INVENTARIO", new BigDecimal("0.27")
        ));
    }

    @Test
    void branchAndCategoryFiltersProduceConsistentSeedKpis() {
        LocalDate seedToday = seedReferenceDate();
        LocalDate from = seedToday.minusDays(59);

        DashboardKpisResponse branchResponse = dashboardService.getKpis(from, seedToday, 1L, null);
        assertKpiValues(branchResponse, Map.of(
                "VENTAS_TOTALES", new BigDecimal("4487300.00"),
                "TICKET_PROMEDIO", new BigDecimal("33487.31"),
                "MARGEN_BRUTO", new BigDecimal("30.59"),
                "NIVEL_AGOTAMIENTO", new BigDecimal("7.50"),
                "BAJA_ROTACION", new BigDecimal("19"),
                "CUMPLIMIENTO_PEDIDOS", new BigDecimal("100.00"),
                "CLIENTES_RECURRENTES", new BigDecimal("25"),
                "ROTACION_INVENTARIO", new BigDecimal("0.28")
        ));

        DashboardKpisResponse categoryResponse = dashboardService.getKpis(from, seedToday, null, "Aseo y Hogar");
        assertKpiValues(categoryResponse, Map.of(
                "VENTAS_TOTALES", new BigDecimal("4435200.00"),
                "TICKET_PROMEDIO", new BigDecimal("28614.19"),
                "MARGEN_BRUTO", new BigDecimal("29.82"),
                "NIVEL_AGOTAMIENTO", new BigDecimal("12.50"),
                "BAJA_ROTACION", new BigDecimal("1"),
                "CUMPLIMIENTO_PEDIDOS", new BigDecimal("100.00"),
                "CLIENTES_RECURRENTES", new BigDecimal("25"),
                "ROTACION_INVENTARIO", new BigDecimal("0.34")
        ));
    }

    @Test
    void chartSeriesMatchSeedDistributionAndTotals() {
        LocalDate seedToday = seedReferenceDate();
        LocalDate from = seedToday.minusDays(59);

        List<BranchSalesPoint> byBranch = dashboardService.getSalesByBranch(from, seedToday, null, null);
        assertEquals(3, byBranch.size());
        BigDecimal branchSum = byBranch.stream()
                .map(BranchSalesPoint::totalSales)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long branchCount = byBranch.stream()
                .mapToLong(BranchSalesPoint::salesCount)
                .sum();
        assertEquals(0, new BigDecimal("13198000.00").compareTo(branchSum));
        assertEquals(400L, branchCount);

        List<DailySalesPoint> daily = dashboardService.getDailySales(from, seedToday, null, null);
        assertEquals(59, daily.size());

        List<TopProductPoint> topProducts = dashboardService.getTopProducts(from, seedToday, null, null);
        assertEquals(10, topProducts.size());
        assertEquals("Papel Higiénico Triple Hoja x12", topProducts.getFirst().productName());
        assertEquals(78L, topProducts.getFirst().unitsSold());
        assertEquals(0, new BigDecimal("1474200.00").compareTo(topProducts.getFirst().totalRevenue()));
        for (int i = 1; i < topProducts.size(); i++) {
            assertTrue(topProducts.get(i - 1).totalRevenue().compareTo(topProducts.get(i).totalRevenue()) >= 0);
        }
    }

    @Test
    void trendAndLowTurnoverSqlQueriesWorkWithBranchAndProductFilters() {
        LocalDate seedToday = seedReferenceDate();

        ProductTrendPoint detergenteTrend = dashboardService.getProductTrend(17L, 30, 1L);
        assertEquals(17L, detergenteTrend.productId());
        assertEquals("Detergente Líquido 2L", detergenteTrend.productName());

        List<ProductTrendPoint> categoryTrends = dashboardService.getProductTrends(seedToday, 30, 1L, "Aseo y Hogar");
        assertEquals(8, categoryTrends.size());

        List<LowTurnoverProductPoint> lowTurnoverBranch1 = dashboardService.getLowTurnoverProducts(
                seedToday.minusDays(29), seedToday, 1L, null, 5);
        assertFalse(lowTurnoverBranch1.isEmpty());

        List<TopProductPoint> branchTop = dashboardService.getProductSales(
                seedToday.minusDays(59), seedToday, 1L, null, 10);
        assertEquals(10, branchTop.size());
    }

    private LocalDate seedReferenceDate() {
        LocalDate reference = jdbcTemplate.queryForObject(
                "SELECT CAST(MAX(fecha) AT TIME ZONE 'UTC' AS DATE) FROM venta",
                LocalDate.class
        );
        return reference != null ? reference : LocalDate.now();
    }

    private static void assertKpiValues(DashboardKpisResponse response, Map<String, BigDecimal> expectedValues) {
        assertEquals(8, response.kpis().size());
        Map<String, KpiMetricResponse> byKey = response.kpis().stream()
                .collect(Collectors.toMap(KpiMetricResponse::key, Function.identity()));
        expectedValues.forEach((key, expected) -> {
            KpiMetricResponse metric = byKey.get(key);
            assertEquals(0, expected.compareTo(metric.value()),
                    () -> "KPI " + key + " esperado=" + expected + " pero fue=" + metric.value());
        });
    }
}
