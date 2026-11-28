package co.superandes;

import co.superandes.scm.controller.ProductController;
import co.superandes.scm.dto.ProductRequest;
import co.superandes.scm.dto.ProductResponse;
import co.superandes.scm.service.ProductService;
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
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class ProductControllerTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private ProductService productService;

    @Autowired
    ProductControllerTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/productos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void gerenteCanListAndGetProductsButCannotMutate() throws Exception {
        ProductResponse sample = sampleResponse(1L, true);
        when(productService.list("Granos", 1L, true)).thenReturn(List.of(sample));
        when(productService.getById(1L)).thenReturn(sample);

        String gerenteToken = tokenFor(2L, "gerente@superandes.co", "ROLE_GERENTE");

        mockMvc.perform(get("/productos")
                        .param("categoria", "Granos")
                        .param("proveedorId", "1")
                        .param("activo", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].price").value(4500.00));

        mockMvc.perform(get("/productos/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supplierName").value("Alimentos del Valle"));

        mockMvc.perform(post("/productos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson()))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/productos/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson()))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/productos/1/desactivar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanCreateUpdateAndDeactivateProduct() throws Exception {
        when(productService.create(any(ProductRequest.class))).thenReturn(sampleResponse(41L, true));
        when(productService.update(eq(41L), any(ProductRequest.class))).thenReturn(sampleResponse(41L, true));
        when(productService.deactivate(41L)).thenReturn(sampleResponse(41L, false));

        String adminToken = tokenFor(1L, "admin@superandes.co", "ROLE_ADMIN");

        mockMvc.perform(post("/productos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(put("/productos/41")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson()))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/productos/41/desactivar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void negativeCostZeroPriceAndBusinessErrorsReturnExpectedJson() throws Exception {
        String adminToken = tokenFor(1L, "admin@superandes.co", "ROLE_ADMIN");

        mockMvc.perform(post("/productos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "",
                                  "category": "Granos",
                                  "cost": -100.00,
                                  "price": 0.00,
                                  "minStock": -1,
                                  "supplierId": 1
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.cost").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.price").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.minStock").isNotEmpty());

        when(productService.create(any(ProductRequest.class)))
                .thenThrow(new BusinessRuleException("No se puede asociar un producto a un proveedor inactivo"));
        mockMvc.perform(post("/productos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No se puede asociar un producto a un proveedor inactivo"));

        when(productService.getById(999L))
                .thenThrow(new ResourceNotFoundException("Producto no encontrado con id: 999"));
        mockMvc.perform(get("/productos/999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    private String tokenFor(Long id, String email, String role) {
        return jwtService.generateToken(new UserPrincipal(
                id, email, "", List.of(new SimpleGrantedAuthority(role))
        ));
    }

    private static ProductResponse sampleResponse(Long id, boolean active) {
        return new ProductResponse(
                id,
                "Arroz Blanco Premium 1kg",
                "Granos y Despensa",
                new BigDecimal("3200.00"),
                new BigDecimal("4500.00"),
                25,
                1L,
                "Alimentos del Valle",
                active
        );
    }

    private static String validJson() {
        return """
                {
                  "name": "Arroz Blanco Premium 1kg",
                  "category": "Granos y Despensa",
                  "cost": 3200.00,
                  "price": 4500.00,
                  "minStock": 25,
                  "supplierId": 1
                }
                """;
    }
}
