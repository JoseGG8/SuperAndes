package co.superandes.scm.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Solicitud para registrar un ajuste manual de inventario.
 */
@Schema(description = "Datos para ajuste manual de inventario")
public record InventoryAdjustmentRequest(
        @Schema(description = "Identificador del producto", example = "1")
        @NotNull(message = "El producto es obligatorio")
        @Positive(message = "El identificador del producto debe ser positivo")
        Long productId,

        @Schema(description = "Identificador de la sucursal", example = "1")
        @NotNull(message = "La sucursal es obligatoria")
        @Positive(message = "El identificador de la sucursal debe ser positivo")
        Long branchId,

        @Schema(description = "Variación de unidades (positiva o negativa, distinta de cero)", example = "-3")
        @NotNull(message = "El ajuste (delta) es obligatorio")
        Integer delta,

        @Schema(description = "Motivo del ajuste manual", example = "Merma por daño de empaque")
        @NotBlank(message = "El motivo del ajuste es obligatorio")
        @Size(max = 255, message = "El motivo no puede superar 255 caracteres")
        String reason
) {
}
