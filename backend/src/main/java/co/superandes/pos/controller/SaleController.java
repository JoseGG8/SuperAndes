package co.superandes.pos.controller;

import co.superandes.pos.dto.SaleRequest;
import co.superandes.pos.dto.SaleResponse;
import co.superandes.pos.dto.SaleSummaryResponse;
import co.superandes.pos.service.SaleService;
import co.superandes.shared.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Controlador REST para el registro y consulta de ventas en el módulo POS.
 */
@RestController
@RequestMapping("/ventas")
@Tag(name = "POS - Ventas", description = "Registro, historial y detalle de ventas")
public class SaleController {

    private final SaleService saleService;

    public SaleController(SaleService saleService) {
        this.saleService = saleService;
    }

    @GetMapping
    @Operation(summary = "Historial de ventas", description = "Lista las ventas ordenadas de más reciente a más antigua con filtros opcionales.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Historial obtenido"),
            @ApiResponse(responseCode = "400", description = "Rango de fechas inválido")
    })
    public ResponseEntity<List<SaleSummaryResponse>> list(
            @Parameter(description = "Fecha inicial (YYYY-MM-DD, opcional)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @Parameter(description = "Fecha final inclusiva (YYYY-MM-DD, opcional)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @Parameter(description = "Filtrar por id de sucursal (opcional)")
            @RequestParam(required = false) Long sucursalId,
            @Parameter(description = "Filtrar por id de cliente (opcional)")
            @RequestParam(required = false) Long clienteId) {
        return ResponseEntity.ok(saleService.list(desde, hasta, sucursalId, clienteId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de venta", description = "Obtiene una venta completa con sus líneas de detalle.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Venta encontrada"),
            @ApiResponse(responseCode = "404", description = "Venta no encontrada")
    })
    public ResponseEntity<SaleResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(saleService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(
            summary = "Registrar venta",
            description = "Registra una venta transaccional: valida stock, usa precio/costo del catálogo, descuenta inventario y calcula el total.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Venta registrada"),
            @ApiResponse(responseCode = "400", description = "Stock insuficiente, producto inactivo o datos inválidos"),
            @ApiResponse(responseCode = "404", description = "Sucursal, cliente o producto no encontrado")
    })
    public ResponseEntity<SaleResponse> create(
            @Valid @RequestBody SaleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(saleService.create(request, principal.getId()));
    }
}
