package co.superandes.dashboard.repository;

import co.superandes.dashboard.dto.BranchSalesPoint;
import co.superandes.dashboard.dto.DailySalesPoint;
import co.superandes.dashboard.dto.LowTurnoverProductPoint;
import co.superandes.dashboard.dto.TopProductPoint;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Consultas SQL parametrizadas de solo lectura para KPIs y gráficos del dashboard.
 */
@Repository
public class DashboardRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public DashboardRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record DashboardFilter(
            Instant startInclusive,
            Instant endExclusive,
            LocalDate fromDate,
            LocalDate toDate,
            Long branchId,
            String category
    ) {
        public boolean hasCategory() {
            return category != null && !category.isBlank();
        }
    }

    public record SalesStats(BigDecimal totalSales, long salesCount, BigDecimal totalCost) {
    }

    public record DepletionStats(long outOfStockProducts, long activeProducts) {
    }

    public record FulfillmentStats(long onTimeOrders, long dueOrders) {
    }

    public record ProductTrendUnits(
            Long productId,
            String productName,
            String category,
            long recentUnits,
            long previousUnits
    ) {
    }

    public SalesStats fetchSalesStats(DashboardFilter filter) {
        MapSqlParameterSource params = baseParams(filter);
        String branchFilter = filter.branchId() != null ? " AND v.sucursal_id = :branchId" : "";

        if (filter.hasCategory()) {
            String sql = """
                    SELECT COALESCE(SUM(dv.cantidad * dv.precio_unitario), 0) AS revenue,
                           COALESCE(SUM(dv.cantidad * dv.costo_unitario), 0) AS total_cost,
                           COUNT(DISTINCT v.id) AS sales_count
                    FROM detalle_venta dv
                    JOIN venta v ON v.id = dv.venta_id
                    JOIN producto p ON p.id = dv.producto_id
                    WHERE v.fecha >= :start AND v.fecha < :end
                    """ + branchFilter + " AND LOWER(p.categoria) = LOWER(:category)";

            return jdbc.queryForObject(sql, params, (rs, rowNum) -> new SalesStats(
                    rs.getBigDecimal("revenue"),
                    rs.getLong("sales_count"),
                    rs.getBigDecimal("total_cost")
            ));
        }

        String salesSql = """
                SELECT COALESCE(SUM(v.total), 0) AS total_sales,
                       COUNT(v.id) AS sales_count
                FROM venta v
                WHERE v.fecha >= :start AND v.fecha < :end
                """ + branchFilter;

        record HeaderStats(BigDecimal totalSales, long salesCount) {}
        HeaderStats header = jdbc.queryForObject(salesSql, params, (rs, rowNum) -> new HeaderStats(
                rs.getBigDecimal("total_sales"),
                rs.getLong("sales_count")
        ));

        String costSql = """
                SELECT COALESCE(SUM(dv.cantidad * dv.costo_unitario), 0) AS total_cost
                FROM detalle_venta dv
                JOIN venta v ON v.id = dv.venta_id
                WHERE v.fecha >= :start AND v.fecha < :end
                """ + branchFilter;

        BigDecimal totalCost = jdbc.queryForObject(costSql, params, BigDecimal.class);
        return new SalesStats(
                header != null ? header.totalSales() : BigDecimal.ZERO,
                header != null ? header.salesCount() : 0L,
                totalCost != null ? totalCost : BigDecimal.ZERO
        );
    }

    public DepletionStats fetchDepletionStats(Long branchId, String category) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String categoryFilter = "";
        if (category != null && !category.isBlank()) {
            categoryFilter = " AND LOWER(p.categoria) = LOWER(:category)";
            params.addValue("category", category.trim());
        }

        String totalSql = "SELECT COUNT(*) FROM producto p WHERE p.activo = TRUE" + categoryFilter;
        Long activeProducts = jdbc.queryForObject(totalSql, params, Long.class);

        String outSql;
        if (branchId != null) {
            params.addValue("branchId", branchId);
            outSql = """
                    SELECT COUNT(*)
                    FROM producto p
                    WHERE p.activo = TRUE
                    """ + categoryFilter + """
                     AND COALESCE((
                        SELECT i.cantidad
                        FROM inventario i
                        WHERE i.producto_id = p.id AND i.sucursal_id = :branchId
                    ), 0) = 0
                    """;
        } else {
            outSql = """
                    SELECT COUNT(*)
                    FROM producto p
                    WHERE p.activo = TRUE
                    """ + categoryFilter + """
                     AND (
                        NOT EXISTS (SELECT 1 FROM inventario i WHERE i.producto_id = p.id)
                        OR EXISTS (SELECT 1 FROM inventario i WHERE i.producto_id = p.id AND i.cantidad = 0)
                    )
                    """;
        }

        Long outOfStock = jdbc.queryForObject(outSql, params, Long.class);
        return new DepletionStats(
                outOfStock != null ? outOfStock : 0L,
                activeProducts != null ? activeProducts : 0L
        );
    }

    public long countLowTurnoverProducts(DashboardFilter filter, int threshold) {
        Instant lowStart = filter.toDate().minusDays(29).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant lowEnd = filter.toDate().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("lowStart", Timestamp.from(lowStart))
                .addValue("lowEnd", Timestamp.from(lowEnd))
                .addValue("threshold", threshold);

        String branchFilter = "";
        if (filter.branchId() != null) {
            branchFilter = " AND v.sucursal_id = :branchId";
            params.addValue("branchId", filter.branchId());
        }

        String categoryFilter = "";
        if (filter.hasCategory()) {
            categoryFilter = " AND LOWER(p.categoria) = LOWER(:category)";
            params.addValue("category", filter.category().trim());
        }

        String sql = """
                WITH sales_30d AS (
                    SELECT dv.producto_id, SUM(dv.cantidad) AS qty
                    FROM detalle_venta dv
                    JOIN venta v ON v.id = dv.venta_id
                    WHERE v.fecha >= :lowStart AND v.fecha < :lowEnd
                """ + branchFilter + """
                    GROUP BY dv.producto_id
                )
                SELECT COUNT(*)
                FROM producto p
                LEFT JOIN sales_30d s ON s.producto_id = p.id
                WHERE p.activo = TRUE
                """ + categoryFilter + " AND COALESCE(s.qty, 0) < :threshold";

        Long count = jdbc.queryForObject(sql, params, Long.class);
        return count != null ? count : 0L;
    }

    public FulfillmentStats fetchOrderFulfillmentStats(DashboardFilter filter) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("fromDate", Date.valueOf(filter.fromDate()))
                .addValue("toDate", Date.valueOf(filter.toDate()));

        StringBuilder whereExtra = new StringBuilder();
        if (filter.branchId() != null) {
            whereExtra.append(" AND pc.sucursal_id = :branchId");
            params.addValue("branchId", filter.branchId());
        }
        if (filter.hasCategory()) {
            whereExtra.append("""
                     AND EXISTS (
                        SELECT 1
                        FROM detalle_pedido dp
                        JOIN producto p ON p.id = dp.producto_id
                        WHERE dp.pedido_id = pc.id AND LOWER(p.categoria) = LOWER(:category)
                    )
                    """);
            params.addValue("category", filter.category().trim());
        }

        String sql = """
                SELECT
                    COALESCE(SUM(CASE
                        WHEN pc.estado = 'RECIBIDO'
                         AND pc.fecha_entrega IS NOT NULL
                         AND pc.fecha_entrega <= pc.fecha_prometida THEN 1 ELSE 0 END), 0) AS on_time,
                    COUNT(*) AS total_due
                FROM pedido_compra pc
                WHERE pc.fecha_prometida >= :fromDate
                  AND pc.fecha_prometida <= :toDate
                  AND pc.estado <> 'CANCELADO'
                """ + whereExtra;

        return jdbc.queryForObject(sql, params, (rs, rowNum) -> new FulfillmentStats(
                rs.getLong("on_time"),
                rs.getLong("total_due")
        ));
    }

    public long countRecurringCustomers(DashboardFilter filter) {
        MapSqlParameterSource params = baseParams(filter);
        StringBuilder joins = new StringBuilder();
        StringBuilder extra = new StringBuilder();
        if (filter.branchId() != null) {
            extra.append(" AND v.sucursal_id = :branchId");
        }
        if (filter.hasCategory()) {
            joins.append(" JOIN detalle_venta dv ON dv.venta_id = v.id JOIN producto p ON p.id = dv.producto_id");
            extra.append(" AND LOWER(p.categoria) = LOWER(:category)");
        }

        String sql = """
                SELECT COUNT(*) FROM (
                    SELECT v.cliente_id
                    FROM venta v
                """ + joins + """
                    WHERE v.cliente_id IS NOT NULL
                      AND v.fecha >= :start AND v.fecha < :end
                """ + extra + """
                    GROUP BY v.cliente_id
                    HAVING COUNT(DISTINCT v.id) > 1
                ) recurring
                """;

        Long count = jdbc.queryForObject(sql, params, Long.class);
        return count != null ? count : 0L;
    }

    public BigDecimal fetchCurrentInventoryCostValue(Long branchId, String category) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder extra = new StringBuilder();
        if (branchId != null) {
            extra.append(" AND i.sucursal_id = :branchId");
            params.addValue("branchId", branchId);
        }
        if (category != null && !category.isBlank()) {
            extra.append(" AND LOWER(p.categoria) = LOWER(:category)");
            params.addValue("category", category.trim());
        }

        String sql = """
                SELECT COALESCE(SUM(i.cantidad * p.costo), 0)
                FROM inventario i
                JOIN producto p ON p.id = i.producto_id
                WHERE p.activo = TRUE
                """ + extra;

        BigDecimal value = jdbc.queryForObject(sql, params, BigDecimal.class);
        return value != null ? value : BigDecimal.ZERO;
    }

    public List<BranchSalesPoint> fetchSalesByBranch(DashboardFilter filter) {
        MapSqlParameterSource params = baseParams(filter);
        String branchFilter = filter.branchId() != null ? " WHERE s.id = :branchId" : "";

        if (filter.hasCategory()) {
            String sql = """
                    WITH branch_cat AS (
                        SELECT v.sucursal_id,
                               COALESCE(SUM(dv.cantidad * dv.precio_unitario), 0) AS total_sales,
                               COUNT(DISTINCT v.id) AS sales_count
                        FROM detalle_venta dv
                        JOIN venta v ON v.id = dv.venta_id
                        JOIN producto p ON p.id = dv.producto_id
                        WHERE v.fecha >= :start AND v.fecha < :end
                          AND LOWER(p.categoria) = LOWER(:category)
                        GROUP BY v.sucursal_id
                    )
                    SELECT s.id AS branch_id,
                           s.nombre AS branch_name,
                           COALESCE(bc.total_sales, 0) AS total_sales,
                           COALESCE(bc.sales_count, 0) AS sales_count
                    FROM sucursal s
                    LEFT JOIN branch_cat bc ON bc.sucursal_id = s.id
                    """ + branchFilter + " ORDER BY total_sales DESC, s.id ASC";

            return jdbc.query(sql, params, (rs, rowNum) -> new BranchSalesPoint(
                    rs.getLong("branch_id"),
                    rs.getString("branch_name"),
                    rs.getBigDecimal("total_sales"),
                    rs.getLong("sales_count")
            ));
        }

        String sql = """
                SELECT s.id AS branch_id,
                       s.nombre AS branch_name,
                       COALESCE(SUM(v.total), 0) AS total_sales,
                       COUNT(v.id) AS sales_count
                FROM sucursal s
                LEFT JOIN venta v ON v.sucursal_id = s.id AND v.fecha >= :start AND v.fecha < :end
                """ + branchFilter + """
                GROUP BY s.id, s.nombre
                ORDER BY total_sales DESC, s.id ASC
                """;

        return jdbc.query(sql, params, (rs, rowNum) -> new BranchSalesPoint(
                rs.getLong("branch_id"),
                rs.getString("branch_name"),
                rs.getBigDecimal("total_sales"),
                rs.getLong("sales_count")
        ));
    }

    public List<DailySalesPoint> fetchDailySales(DashboardFilter filter) {
        MapSqlParameterSource params = baseParams(filter);
        String branchFilter = filter.branchId() != null ? " AND v.sucursal_id = :branchId" : "";

        if (filter.hasCategory()) {
            String sql = """
                    SELECT CAST(v.fecha AT TIME ZONE 'UTC' AS DATE) AS sale_day,
                           COALESCE(SUM(dv.cantidad * dv.precio_unitario), 0) AS total_sales,
                           COUNT(DISTINCT v.id) AS sales_count
                    FROM detalle_venta dv
                    JOIN venta v ON v.id = dv.venta_id
                    JOIN producto p ON p.id = dv.producto_id
                    WHERE v.fecha >= :start AND v.fecha < :end
                    """ + branchFilter + " AND LOWER(p.categoria) = LOWER(:category)"
                    + " GROUP BY sale_day ORDER BY sale_day ASC";

            return jdbc.query(sql, params, (rs, rowNum) -> new DailySalesPoint(
                    rs.getDate("sale_day").toLocalDate(),
                    rs.getBigDecimal("total_sales"),
                    rs.getLong("sales_count")
            ));
        }

        String sql = """
                SELECT CAST(v.fecha AT TIME ZONE 'UTC' AS DATE) AS sale_day,
                       COALESCE(SUM(v.total), 0) AS total_sales,
                       COUNT(v.id) AS sales_count
                FROM venta v
                WHERE v.fecha >= :start AND v.fecha < :end
                """ + branchFilter + " GROUP BY sale_day ORDER BY sale_day ASC";

        return jdbc.query(sql, params, (rs, rowNum) -> new DailySalesPoint(
                rs.getDate("sale_day").toLocalDate(),
                rs.getBigDecimal("total_sales"),
                rs.getLong("sales_count")
        ));
    }

    public List<LowTurnoverProductPoint> fetchLowTurnoverProducts(DashboardFilter filter, int threshold) {
        Instant lowStart = filter.toDate().minusDays(29).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant lowEnd = filter.toDate().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("lowStart", Timestamp.from(lowStart))
                .addValue("lowEnd", Timestamp.from(lowEnd))
                .addValue("threshold", threshold);

        String saleBranchFilter = "";
        String invBranchFilter = "";
        if (filter.branchId() != null) {
            saleBranchFilter = " AND v.sucursal_id = :branchId\n";
            invBranchFilter = " WHERE i.sucursal_id = :branchId\n";
            params.addValue("branchId", filter.branchId());
        }

        String categoryFilter = "";
        if (filter.hasCategory()) {
            categoryFilter = " AND LOWER(p.categoria) = LOWER(:category)\n";
            params.addValue("category", filter.category().trim());
        }

        String sql = """
                WITH sales_30d AS (
                    SELECT dv.producto_id, SUM(dv.cantidad) AS qty
                    FROM detalle_venta dv
                    JOIN venta v ON v.id = dv.venta_id
                    WHERE v.fecha >= :lowStart AND v.fecha < :lowEnd
                """ + saleBranchFilter + """
                    GROUP BY dv.producto_id
                ),
                stock_scope AS (
                    SELECT i.producto_id, SUM(i.cantidad) AS total_stock
                    FROM inventario i
                """ + invBranchFilter + """
                    GROUP BY i.producto_id
                )
                SELECT p.id AS product_id,
                       p.nombre AS product_name,
                       p.categoria AS category,
                       COALESCE(s.qty, 0) AS units_sold,
                       COALESCE(st.total_stock, 0) AS total_stock
                FROM producto p
                LEFT JOIN sales_30d s ON s.producto_id = p.id
                LEFT JOIN stock_scope st ON st.producto_id = p.id
                WHERE p.activo = TRUE
                """ + categoryFilter + """
                  AND COALESCE(s.qty, 0) < :threshold
                ORDER BY units_sold ASC, total_stock DESC, p.id ASC
                """;

        return jdbc.query(sql, params, (rs, rowNum) -> new LowTurnoverProductPoint(
                rs.getLong("product_id"),
                rs.getString("product_name"),
                rs.getString("category"),
                rs.getLong("units_sold"),
                rs.getLong("total_stock")
        ));
    }

    public List<ProductTrendUnits> fetchProductTrendUnits(
            Instant prevStart,
            Instant recentStart,
            Instant endExclusive,
            Long branchId,
            String category,
            Long productId) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("prevStart", Timestamp.from(prevStart))
                .addValue("recentStart", Timestamp.from(recentStart))
                .addValue("endExclusive", Timestamp.from(endExclusive));

        String saleBranchFilter = "";
        if (branchId != null) {
            saleBranchFilter = " AND v.sucursal_id = :branchId\n";
            params.addValue("branchId", branchId);
        }

        StringBuilder productWhere = new StringBuilder();
        if (productId != null) {
            productWhere.append(" AND p.id = :productId\n");
            params.addValue("productId", productId);
        }
        if (category != null && !category.isBlank()) {
            productWhere.append(" AND LOWER(p.categoria) = LOWER(:category)\n");
            params.addValue("category", category.trim());
        }

        String sql = """
                WITH period_units AS (
                    SELECT dv.producto_id,
                           COALESCE(SUM(CASE WHEN v.fecha >= :recentStart AND v.fecha < :endExclusive
                               THEN dv.cantidad ELSE 0 END), 0) AS recent_units,
                           COALESCE(SUM(CASE WHEN v.fecha >= :prevStart AND v.fecha < :recentStart
                               THEN dv.cantidad ELSE 0 END), 0) AS previous_units
                    FROM detalle_venta dv
                    JOIN venta v ON v.id = dv.venta_id
                    WHERE v.fecha >= :prevStart AND v.fecha < :endExclusive
                """ + saleBranchFilter + """
                    GROUP BY dv.producto_id
                )
                SELECT p.id AS product_id,
                       p.nombre AS product_name,
                       p.categoria AS category,
                       COALESCE(pu.recent_units, 0) AS recent_units,
                       COALESCE(pu.previous_units, 0) AS previous_units
                FROM producto p
                LEFT JOIN period_units pu ON pu.producto_id = p.id
                WHERE p.activo = TRUE
                """ + productWhere + """
                ORDER BY (COALESCE(pu.recent_units, 0) + COALESCE(pu.previous_units, 0)) DESC, p.id ASC
                """;

        return jdbc.query(sql, params, (rs, rowNum) -> new ProductTrendUnits(
                rs.getLong("product_id"),
                rs.getString("product_name"),
                rs.getString("category"),
                rs.getLong("recent_units"),
                rs.getLong("previous_units")
        ));
    }

    public List<TopProductPoint> fetchTopProducts(DashboardFilter filter) {
        return fetchProductSales(filter, 10);
    }

    public List<TopProductPoint> fetchProductSales(DashboardFilter filter, int limit) {
        MapSqlParameterSource params = baseParams(filter)
                .addValue("limit", Math.max(1, limit));
        StringBuilder extra = new StringBuilder();
        if (filter.branchId() != null) {
            extra.append(" AND v.sucursal_id = :branchId\n");
        }
        if (filter.hasCategory()) {
            extra.append(" AND LOWER(p.categoria) = LOWER(:category)\n");
        }

        String sql = """
                SELECT p.id AS product_id,
                       p.nombre AS product_name,
                       p.categoria AS category,
                       COALESCE(SUM(dv.cantidad), 0) AS units_sold,
                       COALESCE(SUM(dv.cantidad * dv.precio_unitario), 0) AS total_revenue
                FROM detalle_venta dv
                JOIN venta v ON v.id = dv.venta_id
                JOIN producto p ON p.id = dv.producto_id
                WHERE v.fecha >= :start AND v.fecha < :end
                """ + extra + """
                GROUP BY p.id, p.nombre, p.categoria
                ORDER BY total_revenue DESC, units_sold DESC, p.id ASC
                LIMIT :limit
                """;

        return jdbc.query(sql, params, (rs, rowNum) -> new TopProductPoint(
                rs.getLong("product_id"),
                rs.getString("product_name"),
                rs.getString("category"),
                rs.getLong("units_sold"),
                rs.getBigDecimal("total_revenue")
        ));
    }

    private static MapSqlParameterSource baseParams(DashboardFilter filter) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("start", Timestamp.from(filter.startInclusive()))
                .addValue("end", Timestamp.from(filter.endExclusive()));
        if (filter.branchId() != null) {
            params.addValue("branchId", filter.branchId());
        }
        if (filter.hasCategory()) {
            params.addValue("category", filter.category().trim());
        }
        return params;
    }
}
