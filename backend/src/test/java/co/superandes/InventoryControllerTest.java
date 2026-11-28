package co.superandes;

import co.superandes.scm.controller.InventoryController;
import co.superandes.scm.dto.InventoryAdjustmentRequest;
import co.superandes.scm.dto.InventoryAdjustmentResponse;
import co.superandes.scm.dto.InventoryResponse;
import co.superandes.scm.service.InventoryService;
import co.superandes.shared.config.SecurityConfig;
import co.superandes.shared.exception.BusinessRuleException;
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
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InventoryController.class)
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class InventoryControllerTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private InventoryService inventoryService;

    @Autowired
    InventoryControllerTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/inventario"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void authenticatedUserCanListInventoryAndAdjustments() throws Exception {
        when(inventoryService.list(1L, null, true)).thenReturn(List.of(
                new InventoryResponse(1L, 1L, "Arroz 1kg", "Granos", 1L, "Sede Centro", 10, 25, true)
        ));
        when(inventoryService.listAdjustments(1L, null)).thenReturn(List.of(
                new InventoryAdjustmentResponse(1L, 1L, "Arroz 1kg", 1L, "Sede Centro", -2, "Merma", 2L, Instant.now())
        ));

        String gerenteToken = tokenFor(2L, "gerente@superandes.co", "ROLE_GERENTE");

        mockMvc.perform(get("/inventario")
                        .param("sucursalId", "1")
                        .param("bajoMinimo", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].belowMinimum").value(true))
                .andExpect(jsonPath("$[0].branchName").value("Sede Centro"));

        mockMvc.perform(get("/inventario/ajustes")
                        .param("sucursalId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reason").value("Merma"));
    }

    @Test
    void gerenteAndAdminCanRegisterManualAdjustmentWithAuthenticatedUserId() throws Exception {
        when(inventoryService.adjust(any(InventoryAdjustmentRequest.class), eq(2L))).thenReturn(
                new InventoryAdjustmentResponse(9L, 1L, "Arroz 1kg", 1L, "Sede Centro", -3, "Daño", 2L, Instant.now())
        );

        String gerenteToken = tokenFor(2L, "gerente@superandes.co", "ROLE_GERENTE");

        mockMvc.perform(post("/inventario/ajustes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"branchId\":1,\"delta\":-3,\"reason\":\"Daño\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.userId").value(2));
    }

    @Test
    void invalidPayloadAndNegativeStockReturn400UniformJson() throws Exception {
        String adminToken = tokenFor(1L, "admin@superandes.co", "ROLE_ADMIN");

        mockMvc.perform(post("/inventario/ajustes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"branchId\":1,\"delta\":null,\"reason\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.delta").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.reason").isNotEmpty());

        when(inventoryService.adjust(any(InventoryAdjustmentRequest.class), eq(1L)))
                .thenThrow(new BusinessRuleException("Stock insuficiente"));

        mockMvc.perform(post("/inventario/ajustes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"branchId\":1,\"delta\":-50,\"reason\":\"Prueba\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Stock insuficiente"));
    }

    private String tokenFor(Long id, String email, String role) {
        return jwtService.generateToken(new UserPrincipal(
                id, email, "", List.of(new SimpleGrantedAuthority(role))
        ));
    }
}
