package co.superandes.ai.controller;

import co.superandes.ai.dto.ChatbotAnswerResponse;
import co.superandes.ai.dto.ChatbotQuestionRequest;
import co.superandes.ai.service.ChatbotService;
import co.superandes.shared.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST del chatbot gerencial sobre datos reales (F4-07 a F4-10).
 */
@RestController
@RequestMapping("/ia/chatbot")
@Tag(name = "IA - Chatbot", description = "Consultas en lenguaje natural con function calling y respaldo determinista")
public class ChatbotController {

    private final ChatbotService chatbotService;

    public ChatbotController(ChatbotService chatbotService) {
        this.chatbotService = chatbotService;
    }

    @PostMapping("/preguntar")
    @Operation(
            summary = "Consultar chatbot gerencial",
            description = "Responde preguntas de negocio usando function calling sobre servicios reales "
                    + "(o respaldo determinista si falla el LLM), indica explícitamente si falta información "
                    + "y guarda la interacción en chat_log.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Respuesta generada"),
            @ApiResponse(responseCode = "400", description = "Pregunta vacía o filtros inválidos"),
            @ApiResponse(responseCode = "404", description = "Sucursal no encontrada")
    })
    public ResponseEntity<ChatbotAnswerResponse> ask(
            @Valid @RequestBody ChatbotQuestionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(chatbotService.ask(request, principal.getId()));
    }
}
