package co.superandes.ai.controller;

import co.superandes.ai.dto.ApproveInventoryOrderRequest;
import co.superandes.ai.dto.ApproveInventoryOrderResponse;
import co.superandes.ai.dto.InventoryAnalysisRequest;
import co.superandes.ai.dto.InventoryAnalysisResponse;
import co.superandes.ai.service.InventoryAgentService;
import co.superandes.ai.service.InventoryOrderApprovalService;
import co.superandes.shared.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST del Agente de Inventario (F4-04, F4-05, F4-06).
 */
@RestController
@RequestMapping("/ia/agentes/inventario")
@Tag(name = "IA - Agentes", description = "Ejecución de agentes analíticos y recomendaciones con validación humana")
public class InventoryAgentController {

    private final InventoryAgentService inventoryAgentService;
    private final InventoryOrderApprovalService approvalService;

    public InventoryAgentController(
            InventoryAgentService inventoryAgentService,
            InventoryOrderApprovalService approvalService) {
        this.inventoryAgentService = inventoryAgentService;
        this.approvalService = approvalService;
    }

    @PostMapping("/analizar")
    @Operation(
            summary = "Ejecutar Agente de Inventario",
            description = "Detecta productos en stock 0 o bajo mínimo, consulta la tendencia al Agente Comercial, "
                    + "prioriza por cobertura en días y sugiere cantidades de reposición sin crear pedidos automáticos.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recomendaciones de reposición generadas"),
            @ApiResponse(responseCode = "400", description = "Parámetros inválidos"),
            @ApiResponse(responseCode = "404", description = "Sucursal no encontrada")
    })
    public ResponseEntity<InventoryAnalysisResponse> analyze(
            @RequestBody(required = false) InventoryAnalysisRequest request) {
        return ResponseEntity.ok(inventoryAgentService.analyze(request));
    }

    @PostMapping("/aprobar-pedido")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(
            summary = "Aprobar recomendación y crear pedido",
            description = "Convierte una recomendación de inventario aprobada explícitamente por un usuario "
                    + "en un pedido de compra en estado PENDIENTE mediante PurchaseOrderService.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Pedido creado tras aprobación humana"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o producto/proveedor inactivo"),
            @ApiResponse(responseCode = "404", description = "Producto, proveedor o sucursal no encontrada")
    })
    public ResponseEntity<ApproveInventoryOrderResponse> approveOrder(
            @Valid @RequestBody ApproveInventoryOrderRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(approvalService.approveAndCreateOrder(request, principal.getId()));
    }
}
