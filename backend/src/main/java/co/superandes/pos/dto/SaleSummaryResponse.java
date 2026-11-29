package co.superandes.pos.dto;

import co.superandes.pos.domain.Sale;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Resumen de una venta para listados e historial.
 */
@Schema(description = "Resumen de una venta en historial")
public record SaleSummaryResponse(
        @Schema(description = "Identificador de la venta", example = "1")
        Long id,
        @Schema(description = "Identificador de la sucursal", example = "1")
        Long branchId,
        @Schema(description = "Nombre de la sucursal", example = "Sede Centro")
        String branchName,
        @Schema(description = "Identificador del cliente (opcional)")
        Long customerId,
        @Schema(description = "Nombre del cliente (opcional)")
        String customerName,
        @Schema(description = "Identificador del usuario que registró la venta", example = "1")
        Long userId,
        @Schema(description = "Marca temporal UTC de la venta")
        Instant date,
        @Schema(description = "Total de la venta", example = "9000.00")
        BigDecimal total
) {
    public static SaleSummaryResponse from(Sale sale, String customerName) {
        return new SaleSummaryResponse(
                sale.getId(),
                sale.getBranch().getId(),
                sale.getBranch().getName(),
                sale.getCustomerId(),
                customerName,
                sale.getUserId(),
                sale.getDate(),
                sale.getTotal()
        );
    }
}
