package co.superandes.pos.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Ítem solicitado al registrar una venta; el precio se obtiene exclusivamente del catálogo.
 */
@Schema(description = "Ítem de una venta")
public record SaleItemRequest(
        @Schema(description = "Identificador del producto", example = "1")
        @NotNull(message = "El producto es obligatorio")
        @Positive(message = "El identificador del producto debe ser positivo")
        Long productId,

        @Schema(description = "Cantidad vendida (mayor a cero)", example = "2")
        @NotNull(message = "La cantidad es obligatoria")
        @Positive(message = "La cantidad debe ser mayor a cero")
        Integer quantity
) {
}
