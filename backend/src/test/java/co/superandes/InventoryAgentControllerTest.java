package co.superandes;

import co.superandes.ai.controller.InventoryAgentController;
import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.InventoryAnalysisResponse;
import co.superandes.ai.service.InventoryAgentService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * F4-04 / F4-05 / F4-08: Pruebas WebMvc del endpoint de análisis del Agente de Inventario.
 */
@WebMvcTest(InventoryAgentController.class)
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class InventoryAgentControllerTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private InventoryAgentService inventoryAgentService;

    @Autowired
    InventoryAgentControllerTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void analyzeRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/ia/agentes/inventario/analizar"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void authenticatedUserReceivesInventoryRecommendationsWithAiDisclaimer() throws Exception {
        when(inventoryAgentService.analyze(any())).thenReturn(new InventoryAnalysisResponse(
                true,
                AiConstants.HUMAN_VALIDATION_LABEL,
                false,
                1L,
                14,
                2,
                true,
                List.of(),
                "2 ítems críticos analizados"
        ));

        String token = jwtService.generateToken(new UserPrincipal(
                2L, "gerente@superandes.co", "", List.of(new SimpleGrantedAuthority("ROLE_GERENTE"))
        ));

        mockMvc.perform(post("/ia/agentes/inventario/analizar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sucursalId\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiGenerated").value(true))
                .andExpect(jsonPath("$.disclaimer").value(AiConstants.HUMAN_VALIDATION_LABEL))
                .andExpect(jsonPath("$.commercialAgentConsulted").value(true))
                .andExpect(jsonPath("$.totalCriticalItems").value(2));
    }
}
