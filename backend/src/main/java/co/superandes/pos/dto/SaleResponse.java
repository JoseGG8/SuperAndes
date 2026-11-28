package co.superandes.pos.dto;

import co.superandes.pos.domain.Sale;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Representación completa de una venta registrada en el POS.
 */
@Schema(description = "Detalle de una venta")
public record SaleResponse(
        @Schema(description = "Identificador de la venta", example = "1")
        Long id,
        @Schema(description = "Identificador de la sucursal", example = "1")
        Long branchId,
        @Schema(description = "Nombre de la sucursal", example = "Sede Centro")
        String branchName,
        @Schema(description = "Identificador del cliente (null si fue venta sin cliente)")
        Long customerId,
        @Schema(description = "Nombre del cliente (null si fue venta sin cliente)")
        String customerName,
        @Schema(description = "Identificador del usuario que registró la venta", example = "1")
        Long userId,
        @Schema(description = "Marca temporal UTC de la venta")
        Instant date,
        @Schema(description = "Total calculado en backend", example = "9000.00")
        BigDecimal total,
        @Schema(description = "Ítems vendidos")
        List<SaleItemResponse> items
) {
    public static SaleResponse from(Sale sale, String customerName, Map<Long, String> productNames) {
        List<SaleItemResponse> itemResponses = sale.getItems().stream()
                .map(item -> SaleItemResponse.from(
                        item,
                        productNames.getOrDefault(item.getProductId(), "Producto #" + item.getProductId())))
                .toList();
        return new SaleResponse(
                sale.getId(),
                sale.getBranch().getId(),
                sale.getBranch().getName(),
                sale.getCustomerId(),
                customerName,
                sale.getUserId(),
                sale.getDate(),
                sale.getTotal(),
                itemResponses
        );
    }
}
