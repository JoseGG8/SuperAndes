package co.superandes;

import co.superandes.ai.controller.AiTraceController;
import co.superandes.ai.dto.AgentLogResponse;
import co.superandes.ai.dto.ChatLogResponse;
import co.superandes.ai.service.AiTraceService;
import co.superandes.shared.config.SecurityConfig;
import co.superandes.shared.exception.GlobalExceptionHandler;
import co.superandes.shared.service.JwtService;
import co.superandes.shared.service.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * F4-02: Pruebas WebMvc para los endpoints de trazabilidad de agentes y chatbot.
 */
@WebMvcTest(AiTraceController.class)
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class AiTraceControllerTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private AiTraceService aiTraceService;

    @Autowired
    AiTraceControllerTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void traceEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/ia/agentes/logs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/ia/chatbot/historial"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void authenticatedUserCanQueryAgentLogsAndOwnChatHistory() throws Exception {
        Instant now = Instant.parse("2026-11-29T21:00:00Z");
        when(aiTraceService.listAgentLogs("INVENTARIO")).thenReturn(List.of(
                new AgentLogResponse(1L, "INVENTARIO", "ANALIZAR", "{}", "{\"ok\":true}", now)
        ));
        when(aiTraceService.listChatHistory(2L)).thenReturn(List.of(
                new ChatLogResponse(3L, 2L, "¿Ventas?", "7.98M COP", "getKpis", now)
        ));

        String gerenteToken = tokenFor(2L, "gerente@superandes.co", "ROLE_GERENTE");

        mockMvc.perform(get("/ia/agentes/logs")
                        .param("agente", "INVENTARIO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].agent").value("INVENTARIO"))
                .andExpect(jsonPath("$[0].action").value("ANALIZAR"));

        mockMvc.perform(get("/ia/chatbot/historial")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(2))
                .andExpect(jsonPath("$[0].toolsUsed").value("getKpis"));
    }

    private String tokenFor(Long id, String email, String role) {
        return jwtService.generateToken(new UserPrincipal(
                id, email, "", List.of(new SimpleGrantedAuthority(role))
        ));
    }
}
