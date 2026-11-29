package co.superandes.scm.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;
import java.util.List;

/**
 * Datos de entrada para crear un pedido de compra al proveedor.
 */
@Schema(description = "Solicitud de creación de pedido de compra")
public record PurchaseOrderRequest(
        @Schema(description = "Identificador del proveedor", example = "1")
        @NotNull(message = "El proveedor es obligatorio")
        @Positive(message = "El identificador del proveedor debe ser positivo")
        Long supplierId,

        @Schema(description = "Identificador de la sucursal destino", example = "1")
        @NotNull(message = "La sucursal es obligatoria")
        @Positive(message = "El identificador de la sucursal debe ser positivo")
        Long branchId,

        @Schema(description = "Fecha prometida de entrega (YYYY-MM-DD)", example = "2026-12-03")
        @NotNull(message = "La fecha prometida es obligatoria")
        @FutureOrPresent(message = "La fecha prometida no puede ser anterior a hoy")
        LocalDate promisedDate,

        @Schema(description = "Lista de productos a pedir")
        @NotEmpty(message = "El pedido debe incluir al menos un ítem")
        @Valid
        List<PurchaseOrderItemRequest> items
) {
}
