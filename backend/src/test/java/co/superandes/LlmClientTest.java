package co.superandes;

import co.superandes.ai.client.LlmClient;
import co.superandes.ai.client.LlmCompletionResult;
import co.superandes.ai.client.LlmMessage;
import co.superandes.ai.client.LlmToolDefinition;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.net.SocketTimeoutException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * F4-01: Pruebas unitarias de LlmClient (timeouts, fallback, function calling y caché TTL).
 */
class LlmClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void returnsFallbackImmediatelyWhenApiKeyMissingOrPlaceholder() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        LlmClient unconfigured = new LlmClient(
                builder, objectMapper, Clock.systemUTC(), "", "https://api.openai.com/v1", "gpt-4o-mini", 300, 50);
        LlmClient placeholder = new LlmClient(
                builder, objectMapper, Clock.systemUTC(), "<clave>", "https://api.openai.com/v1", "gpt-4o-mini", 300, 50);

        assertFalse(unconfigured.isConfigured());
        assertFalse(placeholder.isConfigured());

        LlmCompletionResult result = unconfigured.complete(List.of(LlmMessage.user("Hola")));
        assertFalse(result.available());
        assertTrue(result.fallbackReason().contains("LLM_API_KEY"));
        server.verify();
    }

    @Test
    void cachesSuccessfulResponsesUntilTtlExpires() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        MutableClock clock = new MutableClock(Instant.parse("2026-11-29T20:00:00Z"));

        LlmClient client = new LlmClient(
                builder, objectMapper, clock, "sk-test-123", "https://api.example.test/v1/", "gpt-test", 60, 10);

        server.expect(times(2), requestTo("https://api.example.test/v1/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer sk-test-123"))
                .andExpect(jsonPath("$.model").value("gpt-test"))
                .andRespond(withSuccess(
                        "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"Resumen listo\"}}]}",
                        MediaType.APPLICATION_JSON
                ));

        List<LlmMessage> prompt = List.of(
                LlmMessage.system("Eres un analista"),
                LlmMessage.user("Resume ventas")
        );

        LlmCompletionResult first = client.complete(prompt);
        assertTrue(first.available());
        assertFalse(first.fromCache());
        assertEquals("Resumen listo", first.content());

        LlmCompletionResult second = client.complete(prompt);
        assertTrue(second.available());
        assertTrue(second.fromCache());
        assertEquals("Resumen listo", second.content());

        clock.advanceSeconds(61);
        LlmCompletionResult afterExpiry = client.complete(prompt);
        assertTrue(afterExpiry.available());
        assertFalse(afterExpiry.fromCache());
        server.verify();
    }

    @Test
    void parsesToolCallsForFunctionCalling() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        LlmClient client = new LlmClient(
                builder, objectMapper, Clock.systemUTC(), "sk-test-tools", "https://api.example.test/v1", "gpt-test", 0, 0);

        server.expect(once(), requestTo("https://api.example.test/v1/chat/completions"))
                .andExpect(jsonPath("$.tools[0].function.name").value("productosBajoMinimo"))
                .andExpect(jsonPath("$.tool_choice").value("auto"))
                .andRespond(withSuccess("""
                        {
                          "choices": [
                            {
                              "message": {
                                "role": "assistant",
                                "content": null,
                                "tool_calls": [
                                  {
                                    "id": "call_1",
                                    "type": "function",
                                    "function": {
                                      "name": "productosBajoMinimo",
                                      "arguments": "{\\"sucursalId\\":1}"
                                    }
                                  }
                                ]
                              }
                            }
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        LlmToolDefinition tool = new LlmToolDefinition(
                "productosBajoMinimo",
                "Lista productos críticos",
                Map.of("type", "object", "properties", Map.of())
        );

        LlmCompletionResult result = client.complete(
                List.of(LlmMessage.user("¿Qué productos faltan?")),
                List.of(tool)
        );

        assertTrue(result.available());
        assertTrue(result.hasToolCalls());
        assertEquals(1, result.toolCalls().size());
        assertEquals("call_1", result.toolCalls().getFirst().id());
        assertEquals("productosBajoMinimo", result.toolCalls().getFirst().name());
        assertEquals("{\"sucursalId\":1}", result.toolCalls().getFirst().argumentsJson());
        server.verify();
    }

    @Test
    void returnsFallbackWithoutCachingOnHttpErrorsOrTimeouts() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        LlmClient client = new LlmClient(
                builder, objectMapper, Clock.systemUTC(), "sk-test-err", "https://api.example.test/v1", "gpt-test", 120, 10);

        server.expect(once(), requestTo("https://api.example.test/v1/chat/completions"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(once(), requestTo("https://api.example.test/v1/chat/completions"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));
        server.expect(once(), requestTo("https://api.example.test/v1/chat/completions"))
                .andRespond(withSuccess(
                        "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"Recuperado\"}}]}",
                        MediaType.APPLICATION_JSON
                ));

        List<LlmMessage> prompt = List.of(LlmMessage.user("Estado actual"));

        LlmCompletionResult rateLimited = client.complete(prompt);
        assertFalse(rateLimited.available());
        assertTrue(rateLimited.fallbackReason().contains("429"));

        LlmCompletionResult timedOut = client.complete(prompt);
        assertFalse(timedOut.available());
        assertTrue(timedOut.fallbackReason().contains("Tiempo de espera"));

        LlmCompletionResult recovered = client.complete(prompt);
        assertTrue(recovered.available());
        assertEquals("Recuperado", recovered.content());
        server.verify();
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advanceSeconds(long seconds) {
            this.current = this.current.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
