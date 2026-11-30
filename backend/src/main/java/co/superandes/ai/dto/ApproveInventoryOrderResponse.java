package co.superandes.ai.dto;

import co.superandes.scm.dto.PurchaseOrderResponse;

/**
 * Respuesta tras aprobar humanamente una recomendación y generar el pedido en estado PENDIENTE.
 */
public record ApproveInventoryOrderResponse(
        boolean aiGenerated,
        String disclaimer,
        Long approvedByUserId,
        String message,
        PurchaseOrderResponse order
) {
}
