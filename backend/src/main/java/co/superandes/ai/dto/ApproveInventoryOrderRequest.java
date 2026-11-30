package co.superandes.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

/**
 * Datos confirmados por un humano para convertir una recomendación de inventario en pedido de compra (F4-06).
 */
@Schema(description = "Aprobación explícita para crear un pedido de compra desde recomendación del Agente de Inventario")
public record ApproveInventoryOrderRequest(
        @Schema(description = "Identificador del producto a reponer", example = "9")
        @NotNull(message = "El producto es obligatorio")
        @Positive(message = "El identificador del producto debe ser positivo")
        Long productId,

        @Schema(description = "Identificador de la sucursal destino", example = "3")
        @NotNull(message = "La sucursal es obligatoria")
        @Positive(message = "El identificador de la sucursal debe ser positivo")
        Long branchId,

        @Schema(description = "Cantidad aprobada a solicitar", example = "88")
        @NotNull(message = "La cantidad es obligatoria")
        @Positive(message = "La cantidad aprobada debe ser mayor a cero")
        Integer quantity,

        @Schema(description = "Fecha prometida de entrega (YYYY-MM-DD)", example = "2026-12-03")
        @NotNull(message = "La fecha prometida es obligatoria")
        @FutureOrPresent(message = "La fecha prometida no puede ser anterior a hoy")
        LocalDate promisedDate,

        @Schema(description = "Identificador opcional del proveedor; por defecto usa el del catálogo del producto", example = "2")
        @Positive(message = "El identificador del proveedor debe ser positivo")
        Long supplierId
) {
}
