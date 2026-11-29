package co.superandes.scm.controller;

import co.superandes.scm.domain.PurchaseOrderStatus;
import co.superandes.scm.dto.PurchaseOrderRequest;
import co.superandes.scm.dto.PurchaseOrderResponse;
import co.superandes.scm.service.PurchaseOrderService;
import co.superandes.shared.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controlador REST para la gestión de pedidos de compra en el módulo SCM.
 */
@RestController
@RequestMapping("/pedidos-compra")
@Tag(name = "SCM - Pedidos de compra", description = "Gestión y flujo de estados de pedidos a proveedores")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    public PurchaseOrderController(PurchaseOrderService purchaseOrderService) {
        this.purchaseOrderService = purchaseOrderService;
    }

    @GetMapping
    @Operation(summary = "Listar pedidos de compra", description = "Lista pedidos con filtros opcionales por estado, sucursal y proveedor.")
    @ApiResponse(responseCode = "200", description = "Listado de pedidos obtenido")
    public ResponseEntity<List<PurchaseOrderResponse>> list(
            @Parameter(description = "Filtrar por estado (PENDIENTE, APROBADO, RECIBIDO, CANCELADO)")
            @RequestParam(required = false) PurchaseOrderStatus estado,
            @Parameter(description = "Filtrar por id de sucursal")
            @RequestParam(required = false) Long sucursalId,
            @Parameter(description = "Filtrar por id de proveedor")
            @RequestParam(required = false) Long proveedorId) {
        return ResponseEntity.ok(purchaseOrderService.list(estado, sucursalId, proveedorId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar pedido de compra", description = "Obtiene el detalle completo de un pedido por su identificador.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedido encontrado"),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado")
    })
    public ResponseEntity<PurchaseOrderResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Crear pedido de compra", description = "Crea un pedido en estado PENDIENTE validando proveedor, sucursal y productos.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Pedido creado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o regla de negocio incumplida"),
            @ApiResponse(responseCode = "404", description = "Proveedor, sucursal o producto no encontrado")
    })
    public ResponseEntity<PurchaseOrderResponse> create(
            @Valid @RequestBody PurchaseOrderRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(purchaseOrderService.create(request, principal.getId()));
    }

    @PatchMapping("/{id}/aprobar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Aprobar pedido", description = "Transición PENDIENTE → APROBADO.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedido aprobado"),
            @ApiResponse(responseCode = "400", description = "Transición de estado inválida"),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado")
    })
    public ResponseEntity<PurchaseOrderResponse> approve(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.approve(id));
    }

    @PatchMapping("/{id}/recibir")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Recibir pedido", description = "Transición APROBADO → RECIBIDO; registra fecha de entrega e incrementa stock.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedido recibido e inventario actualizado"),
            @ApiResponse(responseCode = "400", description = "Transición de estado inválida"),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado")
    })
    public ResponseEntity<PurchaseOrderResponse> receive(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.receive(id));
    }

    @PatchMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Cancelar pedido", description = "Transición PENDIENTE o APROBADO → CANCELADO.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedido cancelado"),
            @ApiResponse(responseCode = "400", description = "Transición de estado inválida"),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado")
    })
    public ResponseEntity<PurchaseOrderResponse> cancel(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.cancel(id));
    }
}
