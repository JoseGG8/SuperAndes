package co.superandes.dashboard.service;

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
import co.superandes.pos.service.BranchService;
import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Servicio de solo lectura para calcular los 8 KPIs y los 3 gráficos del dashboard gerencial.
 */
@Service
public class DashboardService {

    public static final int DEFAULT_LOW_TURNOVER_THRESHOLD = 5;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final DashboardRepository dashboardRepository;
    private final BranchService branchService;
    private final Clock clock;

    @Autowired
    public DashboardService(DashboardRepository dashboardRepository, BranchService branchService) {
        this(dashboardRepository, branchService, Clock.systemUTC());
    }

    public DashboardService(DashboardRepository dashboardRepository, BranchService branchService, Clock clock) {
        this.dashboardRepository = dashboardRepository;
        this.branchService = branchService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DashboardKpisResponse getKpis(LocalDate from, LocalDate to, Long branchId, String category) {
        DashboardFilter filter = resolveFilter(from, to, branchId, category);
        String periodLabel = filter.fromDate() + " a " + filter.toDate();
        String lowTurnoverPeriod = filter.toDate().minusDays(29) + " a " + filter.toDate() + " (30 días)";

        SalesStats sales = dashboardRepository.fetchSalesStats(filter);
        DepletionStats depletion = dashboardRepository.fetchDepletionStats(filter.branchId(), filter.category());
        long lowTurnoverCount = dashboardRepository.countLowTurnoverProducts(filter, DEFAULT_LOW_TURNOVER_THRESHOLD);
        FulfillmentStats fulfillment = dashboardRepository.fetchOrderFulfillmentStats(filter);
        long recurringCustomers = dashboardRepository.countRecurringCustomers(filter);
        BigDecimal inventoryValue = dashboardRepository.fetchCurrentInventoryCostValue(
                filter.branchId(), filter.category());

        BigDecimal totalSales = scale2(sales.totalSales());
        BigDecimal averageTicket = sales.salesCount() > 0
                ? totalSales.divide(BigDecimal.valueOf(sales.salesCount()), 2, RoundingMode.HALF_UP)
                : zero2();
        BigDecimal grossMarginPct = totalSales.compareTo(BigDecimal.ZERO) > 0
                ? totalSales.subtract(sales.totalCost())
                        .multiply(HUNDRED)
                        .divide(totalSales, 2, RoundingMode.HALF_UP)
                : zero2();
        BigDecimal depletionPct = depletion.activeProducts() > 0
                ? BigDecimal.valueOf(depletion.outOfStockProducts())
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(depletion.activeProducts()), 2, RoundingMode.HALF_UP)
                : zero2();
        BigDecimal fulfillmentPct = fulfillment.dueOrders() > 0
                ? BigDecimal.valueOf(fulfillment.onTimeOrders())
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(fulfillment.dueOrders()), 2, RoundingMode.HALF_UP)
                : zero2();
        BigDecimal inventoryTurnover = inventoryValue.compareTo(BigDecimal.ZERO) > 0
                ? sales.totalCost().divide(inventoryValue, 2, RoundingMode.HALF_UP)
                : zero2();

        List<KpiMetricResponse> kpis = List.of(
                new KpiMetricResponse(
                        "VENTAS_TOTALES",
                        "Ventas totales",
                        totalSales,
                        "COP",
                        "Suma monetaria de todas las ventas registradas en el periodo filtrado.",
                        "Σ venta.total",
                        periodLabel,
                        "venta",
                        sales.salesCount() > 0
                                ? "Se registraron " + sales.salesCount() + " ventas por un total de " + totalSales + " COP."
                                : "No hay ventas registradas para los filtros seleccionados."
                ),
                new KpiMetricResponse(
                        "TICKET_PROMEDIO",
                        "Ticket promedio",
                        averageTicket,
                        "COP",
                        "Valor monetario promedio por transacción de venta.",
                        "Ventas totales / número de ventas",
                        periodLabel,
                        "venta",
                        sales.salesCount() > 0
                                ? "Cada compra promedia " + averageTicket + " COP en el periodo."
                                : "Sin ventas en el periodo para calcular ticket promedio."
                ),
                new KpiMetricResponse(
                        "MARGEN_BRUTO",
                        "Margen bruto %",
                        grossMarginPct,
                        "%",
                        "Porcentaje de ganancia bruta calculado con el precio y costo históricos de cada venta.",
                        "(Ventas − Σ cantidad × costo_unitario) / Ventas × 100",
                        periodLabel,
                        "detalle_venta, producto",
                        grossMarginPct.compareTo(new BigDecimal("25.00")) >= 0
                                ? "Margen saludable (" + grossMarginPct + " %) respecto al costo histórico."
                                : "Margen ajustado (" + grossMarginPct + " %); conviene revisar precios o costos de compra."
                ),
                new KpiMetricResponse(
                        "NIVEL_AGOTAMIENTO",
                        "Nivel de agotamiento %",
                        depletionPct,
                        "%",
                        "Porcentaje de productos activos que presentan stock en cero actualmente.",
                        "Productos con stock = 0 / productos activos × 100",
                        "Estado actual",
                        "inventario, producto",
                        depletion.outOfStockProducts() > 0
                                ? depletion.outOfStockProducts() + " de " + depletion.activeProducts()
                                        + " productos activos tienen agotamiento; revisa recomendaciones del Agente de Inventario."
                                : "No se registran productos agotados en el alcance seleccionado."
                ),
                new KpiMetricResponse(
                        "BAJA_ROTACION",
                        "Productos de baja rotación",
                        BigDecimal.valueOf(lowTurnoverCount),
                        "productos",
                        "Cantidad de productos activos con menos de " + DEFAULT_LOW_TURNOVER_THRESHOLD
                                + " unidades vendidas en los últimos 30 días.",
                        "Productos activos con ventas < 5 unidades en 30 días",
                        lowTurnoverPeriod,
                        "detalle_venta",
                        lowTurnoverCount > 0
                                ? lowTurnoverCount + " productos activos muestran baja demanda (< 5 uds/30 días); evalúa promociones o reducción de compras."
                                : "Todos los productos activos superan el umbral mínimo de rotación."
                ),
                new KpiMetricResponse(
                        "CUMPLIMIENTO_PEDIDOS",
                        "Cumplimiento de pedidos %",
                        fulfillmentPct,
                        "%",
                        "Porcentaje de pedidos programados para el periodo recibidos en o antes de la fecha prometida.",
                        "Pedidos entregados a tiempo / pedidos que debían entregarse × 100",
                        periodLabel,
                        "pedido_compra",
                        fulfillment.dueOrders() > 0
                                ? fulfillment.onTimeOrders() + " de " + fulfillment.dueOrders()
                                        + " pedidos programados se entregaron a tiempo."
                                : "No hubo pedidos con fecha prometida dentro del periodo."
                ),
                new KpiMetricResponse(
                        "CLIENTES_RECURRENTES",
                        "Clientes recurrentes",
                        BigDecimal.valueOf(recurringCustomers),
                        "clientes",
                        "Número de clientes identificados con más de una compra en el periodo.",
                        "Clientes con más de una compra en el periodo",
                        periodLabel,
                        "venta",
                        recurringCustomers > 0
                                ? recurringCustomers + " clientes realizaron múltiples compras durante el periodo."
                                : "No se registran clientes recurrentes en el periodo."
                ),
                new KpiMetricResponse(
                        "ROTACION_INVENTARIO",
                        "Rotación de inventario",
                        inventoryTurnover,
                        "veces",
                        "Veces que el inventario valorizado actual cubre el costo de ventas del periodo.",
                        "Costo de ventas / inventario promedio valorizado",
                        periodLabel,
                        "detalle_venta, inventario",
                        inventoryValue.compareTo(BigDecimal.ZERO) > 0
                                ? "El inventario rotó " + inventoryTurnover + " veces sobre un stock valorizado actual de "
                                        + scale2(inventoryValue) + " COP."
                                : "Inventario valorizado actual en cero; no es posible calcular rotación."
                )
        );

        return new DashboardKpisResponse(
                filter.fromDate(),
                filter.toDate(),
                filter.branchId(),
                filter.category(),
                kpis
        );
    }

    @Transactional(readOnly = true)
    public List<BranchSalesPoint> getSalesByBranch(LocalDate from, LocalDate to, Long branchId, String category) {
        DashboardFilter filter = resolveFilter(from, to, branchId, category);
        return dashboardRepository.fetchSalesByBranch(filter);
    }

    @Transactional(readOnly = true)
    public List<DailySalesPoint> getDailySales(LocalDate from, LocalDate to, Long branchId, String category) {
        DashboardFilter filter = resolveFilter(from, to, branchId, category);
        return dashboardRepository.fetchDailySales(filter);
    }

    @Transactional(readOnly = true)
    public List<TopProductPoint> getTopProducts(LocalDate from, LocalDate to, Long branchId, String category) {
        DashboardFilter filter = resolveFilter(from, to, branchId, category);
        return dashboardRepository.fetchTopProducts(filter);
    }

    @Transactional(readOnly = true)
    public List<TopProductPoint> getProductSales(
            LocalDate from, LocalDate to, Long branchId, String category, int limit) {
        if (limit <= 0) {
            throw new BusinessRuleException("El límite de productos debe ser mayor a cero");
        }
        DashboardFilter filter = resolveFilter(from, to, branchId, category);
        return dashboardRepository.fetchProductSales(filter, limit);
    }

    @Transactional(readOnly = true)
    public List<LowTurnoverProductPoint> getLowTurnoverProducts(
            LocalDate from, LocalDate to, Long branchId, String category, Integer threshold) {
        int resolvedThreshold = threshold != null ? threshold : DEFAULT_LOW_TURNOVER_THRESHOLD;
        if (resolvedThreshold <= 0) {
            throw new BusinessRuleException("El umbral de baja rotación debe ser mayor a cero");
        }
        DashboardFilter filter = resolveFilter(from, to, branchId, category);
        return dashboardRepository.fetchLowTurnoverProducts(filter, resolvedThreshold);
    }

    @Transactional(readOnly = true)
    public List<ProductTrendPoint> getProductTrends(
            LocalDate asOfDate, int days, Long branchId, String category) {
        return queryProductTrends(asOfDate, days, branchId, category, null);
    }

    @Transactional(readOnly = true)
    public ProductTrendPoint getProductTrend(Long productId, int days, Long branchId) {
        if (productId == null) {
            throw new BusinessRuleException("El identificador de producto es obligatorio");
        }
        List<ProductTrendPoint> points = queryProductTrends(null, days, branchId, null, productId);
        if (points.isEmpty()) {
            throw new ResourceNotFoundException("Producto activo no encontrado con id: " + productId);
        }
        return points.getFirst();
    }

    private List<ProductTrendPoint> queryProductTrends(
            LocalDate asOfDate, int days, Long branchId, String category, Long productId) {
        if (days < 2 || days > 180) {
            throw new BusinessRuleException("La ventana de días para tendencia debe estar entre 2 y 180");
        }
        if (branchId != null) {
            branchService.getById(branchId);
        }
        LocalDate resolvedEnd = asOfDate != null ? asOfDate : LocalDate.now(clock);
        int halfDays = days / 2;
        int fullWindowDays = halfDays * 2;
        Instant endExclusive = resolvedEnd.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant recentStart = resolvedEnd.minusDays(halfDays - 1L).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant prevStart = resolvedEnd.minusDays(fullWindowDays - 1L).atStartOfDay(ZoneOffset.UTC).toInstant();
        String normalizedCategory = (category == null || category.isBlank()) ? null : category.trim();

        return dashboardRepository.fetchProductTrendUnits(
                        prevStart, recentStart, endExclusive, branchId, normalizedCategory, productId)
                .stream()
                .map(row -> toProductTrendPoint(row, fullWindowDays))
                .toList();
    }

    private static ProductTrendPoint toProductTrendPoint(ProductTrendUnits row, int windowDays) {
        long recent = row.recentUnits();
        long previous = row.previousUnits();
        BigDecimal avgDailyUnits = BigDecimal.valueOf(recent + previous)
                .divide(BigDecimal.valueOf(windowDays), 2, RoundingMode.HALF_UP);

        if (recent == 0 && previous == 0) {
            return new ProductTrendPoint(
                    row.productId(), row.productName(), row.category(),
                    0, 0, zero2(), "SIN_DATOS", avgDailyUnits
            );
        }

        BigDecimal changePct;
        if (previous == 0) {
            changePct = HUNDRED.setScale(2, RoundingMode.HALF_UP);
        } else {
            changePct = BigDecimal.valueOf(recent - previous)
                    .multiply(HUNDRED)
                    .divide(BigDecimal.valueOf(previous), 2, RoundingMode.HALF_UP);
        }

        String trend;
        if (changePct.compareTo(new BigDecimal("15.00")) >= 0) {
            trend = "CRECIENTE";
        } else if (changePct.compareTo(new BigDecimal("-15.00")) <= 0) {
            trend = "DECRECIENTE";
        } else {
            trend = "ESTABLE";
        }

        return new ProductTrendPoint(
                row.productId(),
                row.productName(),
                row.category(),
                recent,
                previous,
                changePct,
                trend,
                avgDailyUnits
        );
    }

    private DashboardFilter resolveFilter(LocalDate from, LocalDate to, Long branchId, String category) {
        LocalDate today = LocalDate.now(clock);
        LocalDate resolvedTo = to != null ? to : today;
        LocalDate resolvedFrom = from != null ? from : resolvedTo.minusDays(29);

        if (resolvedFrom.isAfter(resolvedTo)) {
            throw new BusinessRuleException("La fecha 'desde' no puede ser posterior a 'hasta'");
        }
        if (branchId != null) {
            branchService.getById(branchId);
        }

        String normalizedCategory = (category == null || category.isBlank()) ? null : category.trim();
        return new DashboardFilter(
                resolvedFrom.atStartOfDay(ZoneOffset.UTC).toInstant(),
                resolvedTo.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant(),
                resolvedFrom,
                resolvedTo,
                branchId,
                normalizedCategory
        );
    }

    private static BigDecimal scale2(BigDecimal value) {
        return value != null ? value.setScale(2, RoundingMode.HALF_UP) : zero2();
    }

    private static BigDecimal zero2() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}
