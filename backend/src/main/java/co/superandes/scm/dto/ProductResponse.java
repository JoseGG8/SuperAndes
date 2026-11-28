package co.superandes.scm.dto;

import co.superandes.scm.domain.Product;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Representación pública de un producto del catálogo.
 */
@Schema(description = "Información de un producto")
public record ProductResponse(
        @Schema(description = "Identificador único", example = "1")
        Long id,
        @Schema(description = "Nombre del producto", example = "Arroz Blanco Premium 1kg")
        String name,
        @Schema(description = "Categoría", example = "Granos y Despensa")
        String category,
        @Schema(description = "Costo actual", example = "3200.00")
        BigDecimal cost,
        @Schema(description = "Precio actual de venta", example = "4500.00")
        BigDecimal price,
        @Schema(description = "Umbral de stock mínimo", example = "25")
        Integer minStock,
        @Schema(description = "Identificador del proveedor", example = "1")
        Long supplierId,
        @Schema(description = "Nombre del proveedor", example = "Alimentos del Valle S.A.S.")
        String supplierName,
        @Schema(description = "Indica si el producto está activo", example = "true")
        Boolean active
) {
    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getCategory(),
                product.getCost(),
                product.getPrice(),
                product.getMinStock(),
                product.getSupplier().getId(),
                product.getSupplier().getName(),
                product.getActive()
        );
    }
}
