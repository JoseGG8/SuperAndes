package co.superandes.ai.client;

import java.util.List;

/**
 * Mensaje estructurado para conversaciones e invocación de herramientas con el LLM.
 */
public record LlmMessage(
        String role,
        String content,
        String toolCallId,
        List<LlmToolCall> toolCalls
) {
    public LlmMessage {
        toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
    }

    public static LlmMessage system(String content) {
        return new LlmMessage("system", content, null, List.of());
    }

    public static LlmMessage user(String content) {
        return new LlmMessage("user", content, null, List.of());
    }

    public static LlmMessage assistant(String content) {
        return new LlmMessage("assistant", content, null, List.of());
    }

    public static LlmMessage assistantToolCalls(String content, List<LlmToolCall> toolCalls) {
        return new LlmMessage("assistant", content, null, toolCalls);
    }

    public static LlmMessage toolResult(String toolCallId, String content) {
        return new LlmMessage("tool", content, toolCallId, List.of());
    }
}
