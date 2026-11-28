package co.superandes;

import co.superandes.pos.controller.BranchController;
import co.superandes.pos.domain.Branch;
import co.superandes.pos.dto.BranchResponse;
import co.superandes.pos.repository.BranchRepository;
import co.superandes.pos.service.BranchService;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BranchController.class)
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class BranchServiceAndControllerTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private BranchService branchService;

    @Autowired
    BranchServiceAndControllerTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void listBranchesRequiresAuthenticationAndReturnsBranches() throws Exception {
        mockMvc.perform(get("/sucursales"))
                .andExpect(status().isUnauthorized());

        when(branchService.list()).thenReturn(List.of(
                new BranchResponse(1L, "Sede Centro", "Bogotá"),
                new BranchResponse(2L, "Sede Norte", "Bogotá")
        ));

        String token = jwtService.generateToken(new UserPrincipal(
                2L, "gerente@superandes.co", "", List.of(new SimpleGrantedAuthority("ROLE_GERENTE"))
        ));

        mockMvc.perform(get("/sucursales")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Sede Centro"))
                .andExpect(jsonPath("$[1].city").value("Bogotá"));
    }

    @Test
    void branchServiceMapsAndThrowsOnMissingBranch() {
        BranchRepository repository = mock(BranchRepository.class);
        Branch centro = new Branch("Sede Centro", "Bogotá");
        ReflectionTestUtils.setField(centro, "id", 1L);

        when(repository.findAllByOrderByIdAsc()).thenReturn(List.of(centro));
        when(repository.findById(99L)).thenReturn(Optional.empty());

        BranchService service = new BranchService(repository);
        assertEquals(1, service.list().size());
        assertEquals("Sede Centro", service.mapAllById().get(1L).name());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(99L));
    }
}
