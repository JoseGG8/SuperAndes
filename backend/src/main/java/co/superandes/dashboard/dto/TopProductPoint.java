package co.superandes.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Punto de datos para el gráfico Top 10 productos más vendidos.
 */
@Schema(description = "Producto en el ranking Top 10 de ventas")
public record TopProductPoint(
        @Schema(description = "Identificador del producto", example = "1")
        Long productId,
        @Schema(description = "Nombre del producto", example = "Arroz Blanco Premium 1kg")
        String productName,
        @Schema(description = "Categoría", example = "Granos y Despensa")
        String category,
        @Schema(description = "Total de unidades vendidas", example = "84")
        long unitsSold,
        @Schema(description = "Ingresos generados por el producto", example = "378000.00")
        BigDecimal totalRevenue
) {
}
