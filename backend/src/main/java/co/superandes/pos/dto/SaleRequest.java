package co.superandes.pos.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

/**
 * Datos de entrada para registrar una venta en el POS.
 */
@Schema(description = "Solicitud de registro de venta")
public record SaleRequest(
        @Schema(description = "Identificador de la sucursal", example = "1")
        @NotNull(message = "La sucursal es obligatoria")
        @Positive(message = "El identificador de la sucursal debe ser positivo")
        Long branchId,

        @Schema(description = "Identificador del cliente (opcional)", example = "1")
        @Positive(message = "El identificador del cliente debe ser positivo")
        Long customerId,

        @Schema(description = "Lista de productos y cantidades")
        @NotEmpty(message = "La venta debe incluir al menos un ítem")
        @Valid
        List<SaleItemRequest> items
) {
}
