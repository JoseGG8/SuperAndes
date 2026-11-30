package co.superandes;

import co.superandes.ai.controller.InventoryAgentController;
import co.superandes.ai.dto.AiConstants;
import co.superandes.ai.dto.ApproveInventoryOrderResponse;
import co.superandes.ai.dto.InventoryAnalysisResponse;
import co.superandes.ai.service.InventoryAgentService;
import co.superandes.ai.service.InventoryOrderApprovalService;
import co.superandes.scm.domain.PurchaseOrderStatus;
import co.superandes.scm.dto.PurchaseOrderItemResponse;
import co.superandes.scm.dto.PurchaseOrderResponse;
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

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

    @MockitoBean
    private InventoryOrderApprovalService approvalService;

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

        mockMvc.perform(post("/ia/agentes/inventario/aprobar-pedido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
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

    @Test
    void authenticatedUserCanApproveRecommendedOrder() throws Exception {
        LocalDate promisedDate = LocalDate.now().plusDays(5);
        when(approvalService.approveAndCreateOrder(any(), eq(1L))).thenReturn(
                new ApproveInventoryOrderResponse(
                        true,
                        AiConstants.HUMAN_VALIDATION_LABEL,
                        1L,
                        "Pedido #12 creado",
                        new PurchaseOrderResponse(
                                12L, 2L, "Lácteos", 3L, "Sede Poblado", 1L,
                                PurchaseOrderStatus.PENDIENTE, Instant.now(), promisedDate, null,
                                List.of(new PurchaseOrderItemResponse(1L, 9L, "Leche Entera", 88))
                        )
                )
        );

        String adminToken = jwtService.generateToken(new UserPrincipal(
                1L, "admin@superandes.co", "", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        ));

        mockMvc.perform(post("/ia/agentes/inventario/aprobar-pedido")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":9,\"branchId\":3,\"quantity\":88,\"promisedDate\":\"" + promisedDate + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aiGenerated").value(true))
                .andExpect(jsonPath("$.order.id").value(12))
                .andExpect(jsonPath("$.order.status").value("PENDIENTE"));

        mockMvc.perform(post("/ia/agentes/inventario/aprobar-pedido")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":9,\"branchId\":3,\"quantity\":0,\"promisedDate\":\"" + promisedDate + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
