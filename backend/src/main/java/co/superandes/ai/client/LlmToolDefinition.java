package co.superandes.ai.client;

import java.util.Map;

/**
 * Definición de función expuesta al LLM mediante function calling.
 */
public record LlmToolDefinition(
        String name,
        String description,
        Map<String, Object> parametersSchema
) {
    public LlmToolDefinition {
        parametersSchema = parametersSchema == null ? Map.of() : Map.copyOf(parametersSchema);
    }
}
