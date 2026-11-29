package co.superandes;

import co.superandes.crm.controller.CustomerController;
import co.superandes.crm.dto.CustomerRequest;
import co.superandes.crm.dto.CustomerResponse;
import co.superandes.crm.service.CustomerService;
import co.superandes.shared.config.SecurityConfig;
import co.superandes.shared.exception.ConflictException;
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
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CustomerController.class)
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class CustomerControllerTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private CustomerService customerService;

    @Autowired
    CustomerControllerTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/clientes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void authenticatedUserCanListGetAndCreateCustomers() throws Exception {
        CustomerResponse sample = new CustomerResponse(
                1L, "Camila Restrepo", "CC-10000001", "cliente01@clientes.example", Instant.now());

        when(customerService.list("CC-10000001")).thenReturn(List.of(sample));
        when(customerService.getById(1L)).thenReturn(sample);
        when(customerService.create(any(CustomerRequest.class))).thenReturn(sample);

        String gerenteToken = tokenFor(2L, "gerente@superandes.co", "ROLE_GERENTE");

        mockMvc.perform(get("/clientes")
                        .param("documento", "CC-10000001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].document").value("CC-10000001"));

        mockMvc.perform(get("/clientes/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("cliente01@clientes.example"));

        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Camila Restrepo\",\"document\":\"CC-10000001\",\"email\":\"cliente01@clientes.example\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void validationConflictAndNotFoundReturnUniformErrorJson() throws Exception {
        String adminToken = tokenFor(1L, "admin@superandes.co", "ROLE_ADMIN");

        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"document\":\"\",\"email\":\"invalido\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.document").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.email").isNotEmpty());

        when(customerService.create(any(CustomerRequest.class)))
                .thenThrow(new ConflictException("Ya existe un cliente registrado con el documento: CC-10000001"));

        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Otra\",\"document\":\"CC-10000001\",\"email\":\"otra@clientes.example\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Ya existe un cliente registrado con el documento: CC-10000001"));

        when(customerService.getById(999L))
                .thenThrow(new ResourceNotFoundException("Cliente no encontrado con id: 999"));

        mockMvc.perform(get("/clientes/999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    private String tokenFor(Long id, String email, String role) {
        return jwtService.generateToken(new UserPrincipal(
                id, email, "", List.of(new SimpleGrantedAuthority(role))
        ));
    }
}
