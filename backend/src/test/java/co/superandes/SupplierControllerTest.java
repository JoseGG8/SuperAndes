package co.superandes;

import co.superandes.scm.controller.SupplierController;
import co.superandes.scm.dto.SupplierRequest;
import co.superandes.scm.dto.SupplierResponse;
import co.superandes.scm.service.SupplierService;
import co.superandes.shared.config.SecurityConfig;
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

@WebMvcTest(SupplierController.class)
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class SupplierControllerTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private SupplierService supplierService;

    @Autowired
    SupplierControllerTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/proveedores"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void gerenteCanListAndGetSuppliers() throws Exception {
        when(supplierService.list(true)).thenReturn(List.of(
                new SupplierResponse(1L, "Alimentos del Valle S.A.S.", "compras@alimentosvalle.example", true)
        ));
        when(supplierService.getById(1L)).thenReturn(
                new SupplierResponse(1L, "Alimentos del Valle S.A.S.", "compras@alimentosvalle.example", true)
        );

        String gerenteToken = tokenFor(2L, "gerente@superandes.co", "ROLE_GERENTE");

        mockMvc.perform(get("/proveedores").param("activo", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("Alimentos del Valle S.A.S."));

        mockMvc.perform(get("/proveedores/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void gerenteCannotMutateSuppliers() throws Exception {
        String gerenteToken = tokenFor(2L, "gerente@superandes.co", "ROLE_GERENTE");

        mockMvc.perform(post("/proveedores")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Proveedor Test\",\"contact\":\"contacto@test.example\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(put("/proveedores/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Proveedor Test\",\"contact\":\"contacto@test.example\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/proveedores/1/desactivar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanCreateUpdateAndDeactivateSupplier() throws Exception {
        when(supplierService.create(any(SupplierRequest.class))).thenReturn(
                new SupplierResponse(6L, "Proveedor Nuevo", "nuevo@test.example", true)
        );
        when(supplierService.update(eq(6L), any(SupplierRequest.class))).thenReturn(
                new SupplierResponse(6L, "Proveedor Editado", "editado@test.example", true)
        );
        when(supplierService.deactivate(6L)).thenReturn(
                new SupplierResponse(6L, "Proveedor Editado", "editado@test.example", false)
        );

        String adminToken = tokenFor(1L, "admin@superandes.co", "ROLE_ADMIN");

        mockMvc.perform(post("/proveedores")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Proveedor Nuevo\",\"contact\":\"nuevo@test.example\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(put("/proveedores/6")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Proveedor Editado\",\"contact\":\"editado@test.example\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Proveedor Editado"));

        mockMvc.perform(patch("/proveedores/6/desactivar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void validationErrorsAndNotFoundReturnUniformErrorJson() throws Exception {
        String adminToken = tokenFor(1L, "admin@superandes.co", "ROLE_ADMIN");

        mockMvc.perform(post("/proveedores")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"contact\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.contact").isNotEmpty());

        when(supplierService.getById(999L))
                .thenThrow(new ResourceNotFoundException("Proveedor no encontrado con id: 999"));

        mockMvc.perform(get("/proveedores/999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Proveedor no encontrado con id: 999"));
    }

    private String tokenFor(Long id, String email, String role) {
        return jwtService.generateToken(new UserPrincipal(
                id, email, "", List.of(new SimpleGrantedAuthority(role))
        ));
    }
}
