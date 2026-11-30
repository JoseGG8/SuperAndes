package co.superandes.ai.controller;

import co.superandes.ai.dto.CommercialAnalysisRequest;
import co.superandes.ai.dto.CommercialAnalysisResponse;
import co.superandes.ai.service.CommercialAgentService;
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
 * Controlador REST del Agente Comercial (F4-03).
 */
@RestController
@RequestMapping("/ia/agentes/comercial")
@Tag(name = "IA - Agentes", description = "Ejecución de agentes analíticos y recomendaciones con validación humana")
public class CommercialAgentController {

    private final CommercialAgentService commercialAgentService;

    public CommercialAgentController(CommercialAgentService commercialAgentService) {
        this.commercialAgentService = commercialAgentService;
    }

    @PostMapping("/analizar")
    @Operation(
            summary = "Ejecutar Agente Comercial",
            description = "Analiza ventas por sucursal, top productos, tendencias y baja rotación de forma determinista, "
                    + "redacta resumen ejecutivo con LLM o respaldo determinista y registra la traza en agent_log.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Análisis comercial generado"),
            @ApiResponse(responseCode = "400", description = "Filtros o rango de fechas inválido"),
            @ApiResponse(responseCode = "404", description = "Sucursal no encontrada")
    })
    public ResponseEntity<CommercialAnalysisResponse> analyze(
            @RequestBody(required = false) CommercialAnalysisRequest request) {
        return ResponseEntity.ok(commercialAgentService.analyze(request));
    }
}
