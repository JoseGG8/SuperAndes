package co.superandes.ai.client;

import java.util.List;

/**
 * Resultado normalizado de una llamada al cliente LLM, con soporte para respaldo determinista.
 */
public record LlmCompletionResult(
        boolean available,
        String content,
        List<LlmToolCall> toolCalls,
        boolean fromCache,
        String fallbackReason
) {
    public LlmCompletionResult {
        toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
    }

    public static LlmCompletionResult ok(String content, List<LlmToolCall> toolCalls, boolean fromCache) {
        return new LlmCompletionResult(true, content == null ? "" : content, toolCalls, fromCache, null);
    }

    public static LlmCompletionResult fallback(String reason) {
        return new LlmCompletionResult(false, "", List.of(), false, reason);
    }

    public LlmCompletionResult cachedCopy() {
        return new LlmCompletionResult(available, content, toolCalls, true, fallbackReason);
    }

    public boolean hasToolCalls() {
        return !toolCalls.isEmpty();
    }
}
