package co.superandes;

import co.superandes.scm.controller.PurchaseOrderController;
import co.superandes.scm.domain.PurchaseOrderStatus;
import co.superandes.scm.dto.PurchaseOrderItemResponse;
import co.superandes.scm.dto.PurchaseOrderRequest;
import co.superandes.scm.dto.PurchaseOrderResponse;
import co.superandes.scm.service.PurchaseOrderService;
import co.superandes.shared.config.SecurityConfig;
import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.exception.GlobalExceptionHandler;
import co.superandes.shared.exception.ResourceNotFoundException;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PurchaseOrderController.class)
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class PurchaseOrderControllerTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private PurchaseOrderService purchaseOrderService;

    @Autowired
    PurchaseOrderControllerTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/pedidos-compra"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void authenticatedUserCanListGetCreateAndTransitionPurchaseOrders() throws Exception {
        PurchaseOrderResponse pending = sampleResponse(11L, PurchaseOrderStatus.PENDIENTE, null);
        PurchaseOrderResponse approved = sampleResponse(11L, PurchaseOrderStatus.APROBADO, null);
        PurchaseOrderResponse received = sampleResponse(11L, PurchaseOrderStatus.RECIBIDO, LocalDate.now());
        PurchaseOrderResponse cancelled = sampleResponse(11L, PurchaseOrderStatus.CANCELADO, null);

        when(purchaseOrderService.list(PurchaseOrderStatus.PENDIENTE, 1L, null)).thenReturn(List.of(pending));
        when(purchaseOrderService.getById(11L)).thenReturn(pending);
        when(purchaseOrderService.create(any(PurchaseOrderRequest.class), eq(2L))).thenReturn(pending);
        when(purchaseOrderService.approve(11L)).thenReturn(approved);
        when(purchaseOrderService.receive(11L)).thenReturn(received);
        when(purchaseOrderService.cancel(11L)).thenReturn(cancelled);

        String gerenteToken = tokenFor(2L, "gerente@superandes.co", "ROLE_GERENTE");

        mockMvc.perform(get("/pedidos-compra")
                        .param("estado", "PENDIENTE")
                        .param("sucursalId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDIENTE"));

        mockMvc.perform(get("/pedidos-compra/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].productName").value("Arroz 1kg"));

        String promisedDate = LocalDate.now().plusDays(3).toString();
        mockMvc.perform(post("/pedidos-compra")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplierId": 1,
                                  "branchId": 1,
                                  "promisedDate": "%s",
                                  "items": [ { "productId": 1, "quantity": 30 } ]
                                }
                                """.formatted(promisedDate)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.userId").value(2));

        mockMvc.perform(patch("/pedidos-compra/11/aprobar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROBADO"));

        mockMvc.perform(patch("/pedidos-compra/11/recibir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECIBIDO"))
                .andExpect(jsonPath("$.deliveredDate").isNotEmpty());

        mockMvc.perform(patch("/pedidos-compra/11/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"));
    }

    @Test
    void validationInvalidTransitionAndNotFoundReturnUniformErrors() throws Exception {
        String adminToken = tokenFor(1L, "admin@superandes.co", "ROLE_ADMIN");

        mockMvc.perform(post("/pedidos-compra")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplierId": 1,
                                  "branchId": 1,
                                  "promisedDate": "2020-01-01",
                                  "items": []
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.promisedDate").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.items").isNotEmpty());

        when(purchaseOrderService.receive(11L))
                .thenThrow(new BusinessRuleException("Solo se pueden recibir pedidos en estado APROBADO"));
        mockMvc.perform(patch("/pedidos-compra/11/recibir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        when(purchaseOrderService.getById(999L))
                .thenThrow(new ResourceNotFoundException("Pedido de compra no encontrado con id: 999"));
        mockMvc.perform(get("/pedidos-compra/999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    private String tokenFor(Long id, String email, String role) {
        return jwtService.generateToken(new UserPrincipal(
                id, email, "", List.of(new SimpleGrantedAuthority(role))
        ));
    }

    private static PurchaseOrderResponse sampleResponse(Long id, PurchaseOrderStatus status, LocalDate delivered) {
        return new PurchaseOrderResponse(
                id,
                1L,
                "Alimentos Valle",
                1L,
                "Sede Centro",
                2L,
                status,
                Instant.now(),
                LocalDate.now().plusDays(3),
                delivered,
                List.of(new PurchaseOrderItemResponse(1L, 1L, "Arroz 1kg", 30))
        );
    }
}
