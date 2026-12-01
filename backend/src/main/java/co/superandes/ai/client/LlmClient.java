package co.superandes.ai.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cliente HTTP resiliente para proveedores LLM compatibles con Chat Completions (F4-01).
 * Aplica timeouts, caché TTL acotada en memoria y respaldo seguro sin propagar fallos.
 */
@Slf4j
@Service
public class LlmClient {

    private static final double DEFAULT_TEMPERATURE = 0.2;
    private static final String PLACEHOLDER_KEY = "<clave>";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final String apiKey;
    private final String model;
    private final Duration cacheTtl;
    private final int cacheMaxEntries;
    private final Object cacheLock = new Object();
    private final Map<String, CacheEntry> responseCache;

    @Autowired
    public LlmClient(
            ObjectMapper objectMapper,
            @Value("${app.ai.llm.api-key:}") String apiKey,
            @Value("${app.ai.llm.base-url:https://api.openai.com/v1}") String baseUrl,
            @Value("${app.ai.llm.model:gpt-4o-mini}") String model,
            @Value("${app.ai.llm.timeout-ms:8000}") long timeoutMs,
            @Value("${app.ai.llm.cache-ttl-seconds:300}") long cacheTtlSeconds,
            @Value("${app.ai.llm.cache-max-entries:200}") int cacheMaxEntries) {
        this(
                configuredRestClientBuilder(timeoutMs),
                objectMapper,
                Clock.systemUTC(),
                apiKey,
                baseUrl,
                model,
                cacheTtlSeconds,
                cacheMaxEntries
        );
    }

    public LlmClient(
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            Clock clock,
            String apiKey,
            String baseUrl,
            String model,
            long cacheTtlSeconds,
            int cacheMaxEntries) {
        this.restClient = restClientBuilder
                .baseUrl(normalizeBaseUrl(baseUrl))
                .build();
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = (model == null || model.isBlank()) ? "gpt-4o-mini" : model.trim();
        this.cacheTtl = cacheTtlSeconds > 0 ? Duration.ofSeconds(cacheTtlSeconds) : Duration.ZERO;
        this.cacheMaxEntries = Math.max(0, cacheMaxEntries);
        this.responseCache = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, CacheEntry> eldest) {
                return size() > LlmClient.this.cacheMaxEntries;
            }
        };
    }

    public boolean isConfigured() {
        return !apiKey.isBlank() && !PLACEHOLDER_KEY.equalsIgnoreCase(apiKey);
    }

    public LlmCompletionResult complete(List<LlmMessage> messages) {
        return complete(messages, List.of());
    }

    public LlmCompletionResult complete(List<LlmMessage> messages, List<LlmToolDefinition> tools) {
        if (messages == null || messages.isEmpty()) {
            return LlmCompletionResult.fallback("No se proporcionaron mensajes para el LLM");
        }
        if (!isConfigured()) {
            return LlmCompletionResult.fallback("LLM_API_KEY no configurada; usando respaldo determinista");
        }

        Map<String, Object> requestBody = buildRequestBody(messages, tools);
        String cacheKey = buildCacheKey(requestBody);
        LlmCompletionResult cached = getCached(cacheKey);
        if (cached != null) {
            return cached.cachedCopy();
        }

        try {
            String rawResponse = restClient.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);

            LlmCompletionResult parsed = parseResponse(rawResponse);
            if (parsed.available()) {
                putCached(cacheKey, parsed);
            }
            return parsed;
        } catch (RestClientResponseException ex) {
            log.warn("Error HTTP del proveedor LLM (status={}): activando respaldo determinista",
                    ex.getStatusCode().value());
            return LlmCompletionResult.fallback("Proveedor LLM respondió HTTP " + ex.getStatusCode().value());
        } catch (RestClientException ex) {
            log.warn("Fallo de comunicación o timeout con el proveedor LLM: {}", ex.getMessage());
            return LlmCompletionResult.fallback("Tiempo de espera agotado o error de red al consultar LLM");
        } catch (JacksonException ex) {
            log.warn("Respuesta JSON inválida del proveedor LLM: activando respaldo determinista");
            return LlmCompletionResult.fallback("Respuesta inválida del proveedor LLM");
        }
    }

    public void clearCache() {
        synchronized (cacheLock) {
            responseCache.clear();
        }
    }

    private Map<String, Object> buildRequestBody(List<LlmMessage> messages, List<LlmToolDefinition> tools) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("temperature", DEFAULT_TEMPERATURE);
        body.put("messages", serializeMessages(messages));
        if (tools != null && !tools.isEmpty()) {
            body.put("tools", serializeTools(tools));
            body.put("tool_choice", "auto");
        }
        return body;
    }

    private static List<Map<String, Object>> serializeMessages(List<LlmMessage> messages) {
        List<Map<String, Object>> serialized = new ArrayList<>(messages.size());
        for (LlmMessage msg : messages) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("role", msg.role());
            item.put("content", msg.content() == null ? "" : msg.content());
            if (msg.toolCallId() != null && !msg.toolCallId().isBlank()) {
                item.put("tool_call_id", msg.toolCallId());
            }
            if (!msg.toolCalls().isEmpty()) {
                item.put("tool_calls", serializeAssistantToolCalls(msg.toolCalls()));
            }
            serialized.add(item);
        }
        return serialized;
    }

    private static List<Map<String, Object>> serializeAssistantToolCalls(List<LlmToolCall> toolCalls) {
        List<Map<String, Object>> serialized = new ArrayList<>(toolCalls.size());
        for (LlmToolCall call : toolCalls) {
            serialized.add(Map.of(
                    "id", call.id(),
                    "type", "function",
                    "function", Map.of(
                            "name", call.name(),
                            "arguments", call.argumentsJson() == null ? "{}" : call.argumentsJson()
                    )
            ));
        }
        return serialized;
    }

    private static List<Map<String, Object>> serializeTools(List<LlmToolDefinition> tools) {
        List<Map<String, Object>> serialized = new ArrayList<>(tools.size());
        for (LlmToolDefinition tool : tools) {
            serialized.add(Map.of(
                    "type", "function",
                    "function", Map.of(
                            "name", tool.name(),
                            "description", tool.description(),
                            "parameters", tool.parametersSchema()
                    )
            ));
        }
        return serialized;
    }

    private LlmCompletionResult parseResponse(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            return LlmCompletionResult.fallback("El proveedor LLM devolvió una respuesta vacía");
        }
        JsonNode root = objectMapper.readTree(rawResponse);
        JsonNode choices = root.path("choices");
        if (!choices.isArray() || choices.isEmpty()) {
            return LlmCompletionResult.fallback("El proveedor LLM no devolvió opciones");
        }

        JsonNode messageNode = choices.get(0).path("message");
        String content = "";
        JsonNode contentNode = messageNode.path("content");
        if (contentNode.isString()) {
            content = contentNode.asString("");
        }

        List<LlmToolCall> toolCalls = new ArrayList<>();
        JsonNode toolCallsNode = messageNode.path("tool_calls");
        if (toolCallsNode.isArray()) {
            for (JsonNode tc : toolCallsNode) {
                String id = tc.path("id").asString("");
                JsonNode fn = tc.path("function");
                String name = fn.path("name").asString("");
                String args = fn.path("arguments").asString("{}");
                if (!name.isBlank()) {
                    toolCalls.add(new LlmToolCall(id, name, args));
                }
            }
        }

        return LlmCompletionResult.ok(content, toolCalls, false);
    }

    private String buildCacheKey(Map<String, Object> requestBody) {
        if (!isCacheEnabled()) {
            return null;
        }
        String serialized = objectMapper.writeValueAsString(requestBody);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(serialized.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            return serialized;
        }
    }

    private LlmCompletionResult getCached(String cacheKey) {
        if (!isCacheEnabled() || cacheKey == null) {
            return null;
        }
        Instant now = clock.instant();
        synchronized (cacheLock) {
            CacheEntry entry = responseCache.get(cacheKey);
            if (entry == null) {
                return null;
            }
            if (!now.isBefore(entry.expiresAt())) {
                responseCache.remove(cacheKey);
                return null;
            }
            return entry.result();
        }
    }

    private void putCached(String cacheKey, LlmCompletionResult result) {
        if (!isCacheEnabled() || cacheKey == null || !result.available()) {
            return;
        }
        Instant expiresAt = clock.instant().plus(cacheTtl);
        synchronized (cacheLock) {
            responseCache.put(cacheKey, new CacheEntry(result, expiresAt));
        }
    }

    private boolean isCacheEnabled() {
        return cacheMaxEntries > 0 && !cacheTtl.isZero() && !cacheTtl.isNegative();
    }

    private static RestClient.Builder configuredRestClientBuilder(long timeoutMs) {
        long safeTimeoutMs = Math.max(500L, timeoutMs);
        Duration timeout = Duration.ofMillis(safeTimeoutMs);
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        return RestClient.builder().requestFactory(requestFactory);
    }

    private static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "https://api.openai.com/v1";
        }
        String trimmed = baseUrl.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private record CacheEntry(LlmCompletionResult result, Instant expiresAt) {
    }
}
