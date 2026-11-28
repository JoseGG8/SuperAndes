package co.superandes.scm.controller;

import co.superandes.scm.dto.InventoryAdjustmentRequest;
import co.superandes.scm.dto.InventoryAdjustmentResponse;
import co.superandes.scm.dto.InventoryResponse;
import co.superandes.scm.service.InventoryService;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controlador REST de consulta de inventario y ajustes manuales en SCM.
 */
@RestController
@RequestMapping("/inventario")
@Tag(name = "SCM - Inventario", description = "Consulta de stock por sucursal y ajustes manuales")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    @Operation(summary = "Consultar inventario", description = "Consulta stock por producto y sucursal con filtros opcionales.")
    @ApiResponse(responseCode = "200", description = "Inventario consultado")
    public ResponseEntity<List<InventoryResponse>> list(
            @Parameter(description = "Filtrar por id de sucursal (opcional)")
            @RequestParam(required = false) Long sucursalId,
            @Parameter(description = "Filtrar por id de producto (opcional)")
            @RequestParam(required = false) Long productoId,
            @Parameter(description = "Filtrar solo productos bajo stock mínimo (opcional)")
            @RequestParam(required = false) Boolean bajoMinimo) {
        return ResponseEntity.ok(inventoryService.list(sucursalId, productoId, bajoMinimo));
    }

    @PostMapping("/ajustes")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(
            summary = "Registrar ajuste manual de inventario",
            description = "Ajusta stock de forma atómica con motivo y usuario auditor; prohíbe stock negativo.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Ajuste registrado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos, delta cero o stock insuficiente"),
            @ApiResponse(responseCode = "404", description = "Producto o sucursal no encontrada")
    })
    public ResponseEntity<InventoryAdjustmentResponse> adjust(
            @Valid @RequestBody InventoryAdjustmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryService.adjust(request, principal.getId()));
    }

    @GetMapping("/ajustes")
    @Operation(summary = "Historial de ajustes", description = "Lista los ajustes manuales de inventario ordenados del más reciente al más antiguo.")
    @ApiResponse(responseCode = "200", description = "Historial de ajustes obtenido")
    public ResponseEntity<List<InventoryAdjustmentResponse>> listAdjustments(
            @Parameter(description = "Filtrar por id de sucursal (opcional)")
            @RequestParam(required = false) Long sucursalId,
            @Parameter(description = "Filtrar por id de producto (opcional)")
            @RequestParam(required = false) Long productoId) {
        return ResponseEntity.ok(inventoryService.listAdjustments(sucursalId, productoId));
    }
}
