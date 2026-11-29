package co.superandes.scm.dto;

import co.superandes.scm.domain.PurchaseOrder;
import co.superandes.scm.domain.PurchaseOrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Representación completa de un pedido de compra.
 */
@Schema(description = "Información de un pedido de compra")
public record PurchaseOrderResponse(
        @Schema(description = "Identificador del pedido", example = "1")
        Long id,
        @Schema(description = "Identificador del proveedor", example = "1")
        Long supplierId,
        @Schema(description = "Nombre del proveedor", example = "Alimentos del Valle S.A.S.")
        String supplierName,
        @Schema(description = "Identificador de la sucursal", example = "1")
        Long branchId,
        @Schema(description = "Nombre de la sucursal", example = "Sede Centro")
        String branchName,
        @Schema(description = "Identificador del usuario que creó el pedido", example = "1")
        Long userId,
        @Schema(description = "Estado actual del pedido", example = "PENDIENTE")
        PurchaseOrderStatus status,
        @Schema(description = "Fecha y hora UTC de creación")
        Instant createdAt,
        @Schema(description = "Fecha prometida de entrega")
        LocalDate promisedDate,
        @Schema(description = "Fecha real de recepción (null si no se ha recibido)")
        LocalDate deliveredDate,
        @Schema(description = "Ítems solicitados")
        List<PurchaseOrderItemResponse> items
) {
    public static PurchaseOrderResponse from(PurchaseOrder order, String branchName) {
        List<PurchaseOrderItemResponse> itemResponses = order.getItems().stream()
                .map(PurchaseOrderItemResponse::from)
                .toList();
        return new PurchaseOrderResponse(
                order.getId(),
                order.getSupplier().getId(),
                order.getSupplier().getName(),
                order.getBranchId(),
                branchName,
                order.getUserId(),
                order.getStatus(),
                order.getCreatedAt(),
                order.getPromisedDate(),
                order.getDeliveredDate(),
                itemResponses
        );
    }
}
