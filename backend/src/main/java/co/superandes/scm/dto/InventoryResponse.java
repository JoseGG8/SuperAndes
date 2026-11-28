package co.superandes.scm.dto;

import co.superandes.scm.domain.Inventory;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Estado actual de inventario para un producto en una sucursal.
 */
@Schema(description = "Registro de inventario por producto y sucursal")
public record InventoryResponse(
        @Schema(description = "Identificador del registro de inventario", example = "1")
        Long id,
        @Schema(description = "Identificador del producto", example = "1")
        Long productId,
        @Schema(description = "Nombre del producto", example = "Arroz Blanco Premium 1kg")
        String productName,
        @Schema(description = "Categoría del producto", example = "Granos y Despensa")
        String category,
        @Schema(description = "Identificador de la sucursal", example = "1")
        Long branchId,
        @Schema(description = "Nombre de la sucursal", example = "Sede Centro")
        String branchName,
        @Schema(description = "Cantidad actual en stock", example = "10")
        Integer quantity,
        @Schema(description = "Stock mínimo configurado en el producto", example = "25")
        Integer minStock,
        @Schema(description = "Indica si el stock actual está por debajo del mínimo", example = "true")
        boolean belowMinimum
) {
    public static InventoryResponse from(Inventory inventory, String branchName) {
        int qty = inventory.getQuantity();
        int min = inventory.getProduct().getMinStock();
        return new InventoryResponse(
                inventory.getId(),
                inventory.getProduct().getId(),
                inventory.getProduct().getName(),
                inventory.getProduct().getCategory(),
                inventory.getBranchId(),
                branchName,
                qty,
                min,
                qty < min
        );
    }
}
