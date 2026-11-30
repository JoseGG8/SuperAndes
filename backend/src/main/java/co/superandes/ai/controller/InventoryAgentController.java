package co.superandes.ai.controller;

import co.superandes.ai.dto.InventoryAnalysisRequest;
import co.superandes.ai.dto.InventoryAnalysisResponse;
import co.superandes.ai.service.InventoryAgentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST del Agente de Inventario (F4-04, F4-05).
 */
@RestController
@RequestMapping("/ia/agentes/inventario")
@Tag(name = "IA - Agentes", description = "Ejecución de agentes analíticos y recomendaciones con validación humana")
public class InventoryAgentController {

    private final InventoryAgentService inventoryAgentService;

    public InventoryAgentController(InventoryAgentService inventoryAgentService) {
        this.inventoryAgentService = inventoryAgentService;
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
}
