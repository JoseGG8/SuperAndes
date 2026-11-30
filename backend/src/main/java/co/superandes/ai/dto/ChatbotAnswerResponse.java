package co.superandes.ai.dto;

import java.util.List;
import java.util.Map;

/**
 * Respuesta del chatbot respaldada por herramientas de negocio, trazabilidad y etiqueta de IA.
 */
public record ChatbotAnswerResponse(
        boolean aiGenerated,
        String disclaimer,
        boolean usedLlm,
        boolean hasEnoughInformation,
        List<String> toolsUsed,
        String answer,
        Map<String, Object> dataSnapshot
) {
}
