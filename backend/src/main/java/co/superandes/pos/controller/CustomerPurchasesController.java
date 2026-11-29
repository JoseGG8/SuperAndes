package co.superandes.pos.controller;

import co.superandes.pos.dto.SaleSummaryResponse;
import co.superandes.pos.service.SaleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controlador en POS para exponer el historial de compras de un cliente sin acoplar CRM hacia POS.
 */
@RestController
@RequestMapping("/clientes")
@Tag(name = "CRM - Clientes", description = "Creación y consulta de clientes")
public class CustomerPurchasesController {

    private final SaleService saleService;

    public CustomerPurchasesController(SaleService saleService) {
        this.saleService = saleService;
    }

    @GetMapping("/{id}/compras")
    @Operation(summary = "Historial de compras del cliente", description = "Lista las ventas del POS asociadas al cliente.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Historial de compras obtenido"),
            @ApiResponse(responseCode = "404", description = "Cliente no encontrado")
    })
    public ResponseEntity<List<SaleSummaryResponse>> listCustomerPurchases(@PathVariable Long id) {
        return ResponseEntity.ok(saleService.listByCustomer(id));
    }
}
