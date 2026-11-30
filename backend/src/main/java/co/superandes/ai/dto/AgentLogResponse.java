package co.superandes.ai.dto;

import java.time.Instant;

/**
 * DTO de salida para registros de ejecución e interacción entre agentes IA.
 */
public record AgentLogResponse(
        Long id,
        String agent,
        String action,
        String input,
        String output,
        Instant date
) {
}
