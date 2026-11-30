package co.superandes;

import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.ApproveInventoryOrderRequest;
import co.superandes.ai.dto.ApproveInventoryOrderResponse;
import co.superandes.ai.service.AiTraceService;
import co.superandes.ai.service.InventoryOrderApprovalService;
import co.superandes.scm.domain.PurchaseOrderStatus;
import co.superandes.scm.dto.ProductResponse;
import co.superandes.scm.dto.PurchaseOrderItemResponse;
import co.superandes.scm.dto.PurchaseOrderRequest;
import co.superandes.scm.dto.PurchaseOrderResponse;
import co.superandes.scm.service.ProductService;
import co.superandes.scm.service.PurchaseOrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * F4-06: Pruebas unitarias para la aprobación humana de recomendaciones hacia pedidos de compra.
 */
@ExtendWith(MockitoExtension.class)
class InventoryOrderApprovalServiceTest {

    @Mock
    private ProductService productService;

    @Mock
    private PurchaseOrderService purchaseOrderService;

    @Mock
    private AiTraceService aiTraceService;

    private InventoryOrderApprovalService approvalService;

    @BeforeEach
    void setUp() {
        approvalService = new InventoryOrderApprovalService(
                productService,
                purchaseOrderService,
                aiTraceService,
                new ObjectMapper()
        );
    }

    @Test
    void approvesOrderResolvingCatalogSupplierAndRecordingTrace() {
        LocalDate promisedDate = LocalDate.now().plusDays(4);
        when(productService.getActiveById(9L)).thenReturn(new ProductResponse(
                9L, "Leche Entera UHT 1L", "Lácteos y Huevos", new BigDecimal("3100.00"),
                new BigDecimal("4400.00"), 35, 2L, "Lácteos de la Sabana Ltda.", true));

        PurchaseOrderResponse createdOrder = new PurchaseOrderResponse(
                11L, 2L, "Lácteos de la Sabana Ltda.", 3L, "Sede Poblado", 2L,
                PurchaseOrderStatus.PENDIENTE, Instant.now(), promisedDate, null,
                List.of(new PurchaseOrderItemResponse(20L, 9L, "Leche Entera UHT 1L", 88))
        );
        when(purchaseOrderService.create(any(PurchaseOrderRequest.class), eq(2L)))
                .thenReturn(createdOrder);

        ApproveInventoryOrderResponse response = approvalService.approveAndCreateOrder(
                new ApproveInventoryOrderRequest(9L, 3L, 88, promisedDate, null),
                2L
        );

        assertTrue(response.aiGenerated());
        assertEquals(AiConstants.HUMAN_VALIDATION_LABEL, response.disclaimer());
        assertEquals(2L, response.approvedByUserId());
        assertEquals(11L, response.order().id());
        assertEquals(PurchaseOrderStatus.PENDIENTE, response.order().status());

        ArgumentCaptor<PurchaseOrderRequest> reqCaptor = ArgumentCaptor.forClass(PurchaseOrderRequest.class);
        verify(purchaseOrderService).create(reqCaptor.capture(), eq(2L));
        assertEquals(2L, reqCaptor.getValue().supplierId());
        assertEquals(3L, reqCaptor.getValue().branchId());
        assertEquals(88, reqCaptor.getValue().items().getFirst().quantity());

        verify(aiTraceService).recordAgentAction(
                eq("INVENTARIO"), eq("APROBAR_PEDIDO_RECOMENDADO"), anyString(), anyString());
    }
}
