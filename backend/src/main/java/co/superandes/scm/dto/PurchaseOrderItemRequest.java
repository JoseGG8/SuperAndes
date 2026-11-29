package co.superandes.scm.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Línea de producto solicitada en un pedido de compra.
 */
@Schema(description = "Ítem de pedido de compra")
public record PurchaseOrderItemRequest(
        @Schema(description = "Identificador del producto", example = "1")
        @NotNull(message = "El producto es obligatorio")
        @Positive(message = "El identificador del producto debe ser positivo")
        Long productId,

        @Schema(description = "Cantidad solicitada (mayor a cero)", example = "30")
        @NotNull(message = "La cantidad es obligatoria")
        @Positive(message = "La cantidad debe ser mayor a cero")
        Integer quantity
) {
}
