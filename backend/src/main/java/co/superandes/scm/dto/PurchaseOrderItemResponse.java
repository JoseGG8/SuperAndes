package co.superandes.scm.dto;

import co.superandes.scm.domain.PurchaseOrderItem;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Detalle de un producto incluido en un pedido de compra.
 */
@Schema(description = "Ítem de un pedido de compra")
public record PurchaseOrderItemResponse(
        @Schema(description = "Identificador de la línea", example = "1")
        Long id,
        @Schema(description = "Identificador del producto", example = "1")
        Long productId,
        @Schema(description = "Nombre del producto", example = "Arroz Blanco Premium 1kg")
        String productName,
        @Schema(description = "Cantidad solicitada", example = "30")
        Integer quantity
) {
    public static PurchaseOrderItemResponse from(PurchaseOrderItem item) {
        return new PurchaseOrderItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProduct().getName(),
                item.getQuantity()
        );
    }
}
