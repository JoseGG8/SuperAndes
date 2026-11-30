package co.superandes.ai.dto;

import java.time.Instant;

/**
 * DTO de salida para el historial de consultas del chatbot.
 */
public record ChatLogResponse(
        Long id,
        Long userId,
        String question,
        String answer,
        String toolsUsed,
        Instant date
) {
}
