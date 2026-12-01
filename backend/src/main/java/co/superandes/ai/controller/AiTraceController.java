package co.superandes.ai.controller;

import co.superandes.ai.dto.AgentLogResponse;
import co.superandes.ai.dto.ChatLogResponse;
import co.superandes.ai.service.AiTraceService;
import co.superandes.shared.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controlador REST para consultar trazas de agentes e historial de chatbot (F4-02).
 */
@RestController
@RequestMapping("/ia")
@Tag(name = "IA - Trazabilidad", description = "Registro de ejecuciones de agentes y consultas del chatbot")
public class AiTraceController {

    private final AiTraceService aiTraceService;

    public AiTraceController(AiTraceService aiTraceService) {
        this.aiTraceService = aiTraceService;
    }

    @GetMapping("/agentes/logs")
    @Operation(
            summary = "Consultar logs de agentes IA",
            description = "Lista las ejecuciones e interacciones registradas en agent_log ordenadas de más reciente a más antigua.")
    @ApiResponse(responseCode = "200", description = "Logs consultados")
    public ResponseEntity<List<AgentLogResponse>> listAgentLogs(
            @Parameter(description = "Filtrar por nombre de agente (opcional)")
            @RequestParam(required = false) String agente) {
        return ResponseEntity.ok(aiTraceService.listAgentLogs(agente));
    }

    @GetMapping("/chatbot/historial")
    @Operation(
            summary = "Consultar historial del chatbot",
            description = "Lista las preguntas, respuestas y herramientas usadas del usuario autenticado.")
    @ApiResponse(responseCode = "200", description = "Historial consultado")
    public ResponseEntity<List<ChatLogResponse>> listChatHistory(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(aiTraceService.listChatHistory(principal.getId()));
    }
}
