package co.superandes.ai.service;

import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.ApproveInventoryOrderRequest;
import co.superandes.ai.dto.ApproveInventoryOrderResponse;
import co.superandes.scm.dto.ProductResponse;
import co.superandes.scm.dto.PurchaseOrderItemRequest;
import co.superandes.scm.dto.PurchaseOrderRequest;
import co.superandes.scm.dto.PurchaseOrderResponse;
import co.superandes.scm.service.ProductService;
import co.superandes.scm.service.PurchaseOrderService;
import co.superandes.shared.exception.BusinessRuleException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/**
 * Servicio de aprobación humana (F4-06): convierte una recomendación del Agente de Inventario
 * en un pedido de compra PENDIENTE usando exclusivamente {@link PurchaseOrderService}.
 */
@Service
public class InventoryOrderApprovalService {

    private final ProductService productService;
    private final PurchaseOrderService purchaseOrderService;
    private final AiTraceService aiTraceService;
    private final ObjectMapper objectMapper;

    public InventoryOrderApprovalService(
            ProductService productService,
            PurchaseOrderService purchaseOrderService,
            AiTraceService aiTraceService,
            ObjectMapper objectMapper) {
        this.productService = productService;
        this.purchaseOrderService = purchaseOrderService;
        this.aiTraceService = aiTraceService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ApproveInventoryOrderResponse approveAndCreateOrder(
            ApproveInventoryOrderRequest request,
            Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessRuleException("Se requiere un usuario autenticado para aprobar el pedido");
        }

        ProductResponse product = productService.getActiveById(request.productId());
        Long resolvedSupplierId = request.supplierId() != null
                ? request.supplierId()
                : product.supplierId();

        PurchaseOrderRequest orderRequest = new PurchaseOrderRequest(
                resolvedSupplierId,
                request.branchId(),
                request.promisedDate(),
                List.of(new PurchaseOrderItemRequest(request.productId(), request.quantity()))
        );

        PurchaseOrderResponse createdOrder = purchaseOrderService.create(orderRequest, userId);

        aiTraceService.recordAgentAction(
                InventoryAgentService.AGENT_NAME,
                "APROBAR_PEDIDO_RECOMENDADO",
                toJson(Map.of(
                        "approvedByUserId", userId,
                        "productId", request.productId(),
                        "branchId", request.branchId(),
                        "supplierId", resolvedSupplierId,
                        "quantity", request.quantity(),
                        "promisedDate", request.promisedDate().toString()
                )),
                toJson(Map.of(
                        "orderId", createdOrder.id(),
                        "status", createdOrder.status().name()
                ))
        );

        return new ApproveInventoryOrderResponse(
                true,
                AiConstants.HUMAN_VALIDATION_LABEL,
                userId,
                "Recomendación aprobada manualmente y convertida en pedido #" + createdOrder.id()
                        + " (" + createdOrder.status() + ").",
                createdOrder
        );
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            return String.valueOf(value);
        }
    }
}
