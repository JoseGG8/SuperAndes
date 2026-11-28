package co.superandes.pos.dto;

import co.superandes.pos.domain.SaleItem;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Detalle de un ítem vendido con el precio aplicado del catálogo.
 */
@Schema(description = "Ítem registrado de una venta")
public record SaleItemResponse(
        @Schema(description = "Identificador del detalle", example = "1")
        Long id,
        @Schema(description = "Identificador del producto", example = "1")
        Long productId,
        @Schema(description = "Nombre del producto", example = "Arroz Blanco Premium 1kg")
        String productName,
        @Schema(description = "Cantidad vendida", example = "2")
        Integer quantity,
        @Schema(description = "Precio unitario aplicado al vender", example = "4500.00")
        BigDecimal unitPrice,
        @Schema(description = "Subtotal de la línea", example = "9000.00")
        BigDecimal subtotal
) {
    public static SaleItemResponse from(SaleItem item, String productName) {
        BigDecimal subtotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return new SaleItemResponse(
                item.getId(),
                item.getProductId(),
                productName,
                item.getQuantity(),
                item.getUnitPrice(),
                subtotal
        );
    }
}
