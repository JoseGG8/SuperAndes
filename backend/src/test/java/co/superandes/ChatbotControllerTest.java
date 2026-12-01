package co.superandes;

import co.superandes.ai.controller.ChatbotController;
import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.ChatbotAnswerResponse;
import co.superandes.ai.service.ChatbotService;
import co.superandes.shared.config.SecurityConfig;
import co.superandes.shared.exception.GlobalExceptionHandler;
import co.superandes.shared.service.JwtService;
import co.superandes.shared.service.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * F4-07 / F4-08: Pruebas WebMvc del endpoint POST /ia/chatbot/preguntar.
 */
@WebMvcTest(ChatbotController.class)
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class ChatbotControllerTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private ChatbotService chatbotService;

    @Autowired
    ChatbotControllerTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void chatbotEndpointRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/ia/chatbot/preguntar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"¿KPIs?\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void authenticatedUserCanAskChatbotAndValidationRejectsBlankQuestion() throws Exception {
        when(chatbotService.ask(any(), eq(2L))).thenReturn(new ChatbotAnswerResponse(
                true,
                AiConstants.HUMAN_VALIDATION_LABEL,
                false,
                true,
                List.of("productosMasVendidos"),
                "Papel Higiénico Triple Hoja x12 lidera las ventas.",
                Map.of()
        ));

        String gerenteToken = jwtService.generateToken(new UserPrincipal(
                2L, "gerente@superandes.co", "", List.of(new SimpleGrantedAuthority("ROLE_GERENTE"))
        ));

        mockMvc.perform(post("/ia/chatbot/preguntar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"¿Cuál es el producto más vendido?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiGenerated").value(true))
                .andExpect(jsonPath("$.disclaimer").value(AiConstants.HUMAN_VALIDATION_LABEL))
                .andExpect(jsonPath("$.hasEnoughInformation").value(true))
                .andExpect(jsonPath("$.toolsUsed[0]").value("productosMasVendidos"));

        mockMvc.perform(post("/ia/chatbot/preguntar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.pregunta").isNotEmpty());
    }
}
