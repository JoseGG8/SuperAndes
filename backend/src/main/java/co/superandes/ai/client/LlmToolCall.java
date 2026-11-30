package co.superandes.ai.client;

/**
 * Invocación de herramienta solicitada por el modelo LLM.
 */
public record LlmToolCall(
        String id,
        String name,
        String argumentsJson
) {
}
