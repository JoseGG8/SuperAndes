package co.superandes.scm.dto;

import co.superandes.scm.domain.InventoryAdjustment;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Respuesta tras consultar o registrar un ajuste manual de inventario.
 */
@Schema(description = "Registro de ajuste manual de inventario")
public record InventoryAdjustmentResponse(
        @Schema(description = "Identificador del ajuste", example = "1")
        Long id,
        @Schema(description = "Identificador del producto", example = "1")
        Long productId,
        @Schema(description = "Nombre del producto", example = "Arroz Blanco Premium 1kg")
        String productName,
        @Schema(description = "Identificador de la sucursal", example = "1")
        Long branchId,
        @Schema(description = "Nombre de la sucursal", example = "Sede Centro")
        String branchName,
        @Schema(description = "Variación aplicada", example = "-3")
        Integer delta,
        @Schema(description = "Motivo registrado", example = "Merma por daño de empaque")
        String reason,
        @Schema(description = "Identificador del usuario que realizó el ajuste", example = "1")
        Long userId,
        @Schema(description = "Marca temporal UTC del ajuste")
        Instant date
) {
    public static InventoryAdjustmentResponse from(InventoryAdjustment adjustment, String branchName) {
        return new InventoryAdjustmentResponse(
                adjustment.getId(),
                adjustment.getProduct().getId(),
                adjustment.getProduct().getName(),
                adjustment.getBranchId(),
                branchName,
                adjustment.getDelta(),
                adjustment.getReason(),
                adjustment.getUserId(),
                adjustment.getDate()
        );
    }
}
