package co.superandes;

import co.superandes.pos.controller.CustomerPurchasesController;
import co.superandes.pos.controller.SaleController;
import co.superandes.pos.dto.SaleItemResponse;
import co.superandes.pos.dto.SaleRequest;
import co.superandes.pos.dto.SaleResponse;
import co.superandes.pos.dto.SaleSummaryResponse;
import co.superandes.pos.service.SaleService;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {SaleController.class, CustomerPurchasesController.class})
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class SaleControllerTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private SaleService saleService;

    @Autowired
    SaleControllerTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void unauthenticatedSaleReturns401() throws Exception {
        mockMvc.perform(post("/ventas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branchId\":1,\"items\":[{\"productId\":1,\"quantity\":2}]}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void authenticatedUserCanRegisterSaleWithBackendCalculatedTotal() throws Exception {
        SaleResponse response = new SaleResponse(
                401L,
                1L,
                "Sede Centro",
                null,
                null,
                2L,
                Instant.now(),
                new BigDecimal("9000.00"),
                List.of(new SaleItemResponse(1L, 1L, "Arroz 1kg", 2, new BigDecimal("4500.00"), new BigDecimal("9000.00")))
        );

        when(saleService.create(any(SaleRequest.class), eq(2L))).thenReturn(response);

        String gerenteToken = tokenFor(2L, "gerente@superandes.co", "ROLE_GERENTE");

        mockMvc.perform(post("/ventas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "branchId": 1,
                                  "items": [
                                    { "productId": 1, "quantity": 2, "unitPrice": 1.00 }
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(401))
                .andExpect(jsonPath("$.total").value(9000.00))
                .andExpect(jsonPath("$.userId").value(2));
    }

    @Test
    void validationStockAndNotFoundErrorsReturnUniformJson() throws Exception {
        String adminToken = tokenFor(1L, "admin@superandes.co", "ROLE_ADMIN");

        mockMvc.perform(post("/ventas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branchId\":null,\"items\":[{\"productId\":1,\"quantity\":0}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.branchId").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors['items[0].quantity']").isNotEmpty());

        when(saleService.create(any(SaleRequest.class), eq(1L)))
                .thenThrow(new BusinessRuleException("Stock insuficiente para el producto 1 en la sucursal 1"));
        mockMvc.perform(post("/ventas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branchId\":1,\"items\":[{\"productId\":1,\"quantity\":50}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Stock insuficiente para el producto 1 en la sucursal 1"));

        when(saleService.create(any(SaleRequest.class), eq(1L)))
                .thenThrow(new ResourceNotFoundException("Sucursal no encontrada con id: 99"));
        mockMvc.perform(post("/ventas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branchId\":99,\"items\":[{\"productId\":1,\"quantity\":1}]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void historyDetailAndCustomerPurchasesEndpointsWorkAndHandleErrors() throws Exception {
        String gerenteToken = tokenFor(2L, "gerente@superandes.co", "ROLE_GERENTE");

        SaleSummaryResponse summary = new SaleSummaryResponse(
                10L, 1L, "Sede Centro", 5L, "Camila Restrepo", 2L, Instant.now(), new BigDecimal("9000.00"));
        when(saleService.list(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 28), 1L, null))
                .thenReturn(List.of(summary));

        mockMvc.perform(get("/ventas")
                        .param("desde", "2026-11-01")
                        .param("hasta", "2026-11-28")
                        .param("sucursalId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].branchName").value("Sede Centro"));

        SaleResponse detail = new SaleResponse(
                10L, 1L, "Sede Centro", 5L, "Camila Restrepo", 2L, Instant.now(),
                new BigDecimal("9000.00"),
                List.of(new SaleItemResponse(1L, 1L, "Arroz 1kg", 2, new BigDecimal("4500.00"), new BigDecimal("9000.00"))));
        when(saleService.getById(10L)).thenReturn(detail);

        mockMvc.perform(get("/ventas/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].productName").value("Arroz 1kg"));

        when(saleService.listByCustomer(5L)).thenReturn(List.of(summary));
        mockMvc.perform(get("/clientes/5/compras")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].customerId").value(5));

        mockMvc.perform(get("/clientes/5/compras"))
                .andExpect(status().isUnauthorized());
    }

    private String tokenFor(Long id, String email, String role) {
        return jwtService.generateToken(new UserPrincipal(
                id, email, "", List.of(new SimpleGrantedAuthority(role))
        ));
    }
}
