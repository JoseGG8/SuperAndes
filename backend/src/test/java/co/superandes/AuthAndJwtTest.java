package co.superandes;

import co.superandes.shared.config.SecurityConfig;
import co.superandes.shared.controller.AuthController;
import co.superandes.shared.domain.Role;
import co.superandes.shared.domain.RoleName;
import co.superandes.shared.domain.User;
import co.superandes.shared.exception.GlobalExceptionHandler;
import co.superandes.shared.repository.UserRepository;
import co.superandes.shared.service.AuthService;
import co.superandes.shared.service.CustomUserDetailsService;
import co.superandes.shared.service.JwtService;
import co.superandes.shared.service.UserPrincipal;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AuthController.class, AuthAndJwtTest.ProtectedTestController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        AuthService.class,
        CustomUserDetailsService.class,
        GlobalExceptionHandler.class,
        AuthAndJwtTest.TestControllerConfig.class
})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class AuthAndJwtTest {

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;

    @MockitoBean
    private UserRepository userRepository;

    @Autowired
    AuthAndJwtTest(MockMvc mockMvc, ObjectMapper objectMapper) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
    }

    @Test
    void loginWithValidCredentialsReturnsJwtAndGrantsAccessToProtectedEndpoints() throws Exception {
        User admin = buildUser(1L, "admin@superandes.co", "Admin123!", RoleName.ADMIN);
        when(userRepository.findByEmailIgnoreCase("admin@superandes.co")).thenReturn(Optional.of(admin));

        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ADMIN@superandes.co\",\"password\":\"Admin123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInMs").value(3600000))
                .andExpect(jsonPath("$.email").value("admin@superandes.co"))
                .andExpect(jsonPath("$.roles[0]").value("ADMIN"))
                .andReturn();

        JsonNode json = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = json.get("token").asString();

        mockMvc.perform(get("/test-auth/protected")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value("1:admin@superandes.co"));

        mockMvc.perform(get("/test-auth/admin-only")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value("ok-admin"));
    }

    @Test
    void gerenteRoleGetsForbiddenOnAdminOnlyEndpoint() throws Exception {
        User gerente = buildUser(2L, "gerente@superandes.co", "Gerente123!", RoleName.GERENTE);
        when(userRepository.findByEmailIgnoreCase("gerente@superandes.co")).thenReturn(Optional.of(gerente));

        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"gerente@superandes.co\",\"password\":\"Gerente123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("GERENTE"))
                .andReturn();

        String token = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("token").asString();

        mockMvc.perform(get("/test-auth/protected")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/test-auth/admin-only")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.path").value("/test-auth/admin-only"));
    }

    @Test
    void loginWithWrongPasswordReturnsUniform401() throws Exception {
        User admin = buildUser(1L, "admin@superandes.co", "Admin123!", RoleName.ADMIN);
        when(userRepository.findByEmailIgnoreCase("admin@superandes.co")).thenReturn(Optional.of(admin));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@superandes.co\",\"password\":\"WrongPass!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/auth/login"));
    }

    @Test
    void loginWithInvalidPayloadReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"no-es-correo\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.email").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.password").isNotEmpty());
    }

    @Test
    void invalidOrMissingBearerTokenReturns401OnProtectedRoute() throws Exception {
        mockMvc.perform(get("/test-auth/protected"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/test-auth/protected")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido.firma"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void jwtServiceRejectsExpiredTamperedAndWeakSecrets() {
        UserPrincipal principal = new UserPrincipal(
                10L,
                "admin@superandes.co",
                "",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );

        JwtService weakSecretService = new JwtService("corto", 60000);
        assertThrows(IllegalStateException.class, () -> weakSecretService.generateToken(principal));

        JwtService expiredService = new JwtService("superandes-clave-jwt-pruebas-con-mas-de-32-bytes!", -1000);
        String expiredToken = expiredService.generateToken(principal);
        assertThrows(ExpiredJwtException.class, () -> expiredService.parseAndValidate(expiredToken));

        JwtService validService = new JwtService("superandes-clave-jwt-pruebas-con-mas-de-32-bytes!", 60000);
        String validToken = validService.generateToken(principal);
        UserPrincipal parsed = validService.parseAndValidate(validToken);
        assertEquals(10L, parsed.getId());
        assertEquals("admin@superandes.co", parsed.getEmail());

        JwtService otherKeyService = new JwtService("otra-clave-completamente-diferente-de-32-bytes!", 60000);
        assertThrows(JwtException.class, () -> otherKeyService.parseAndValidate(validToken));
    }

    @Test
    void customUserDetailsServiceThrowsWhenUserNotFound() {
        UserRepository repo = mock(UserRepository.class);
        when(repo.findByEmailIgnoreCase("nadie@superandes.co")).thenReturn(Optional.empty());
        CustomUserDetailsService service = new CustomUserDetailsService(repo);
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("nadie@superandes.co"));
    }

    private static User buildUser(Long id, String email, String rawPassword, RoleName roleName) {
        User user = new User(email, ENCODER.encode(rawPassword));
        ReflectionTestUtils.setField(user, "id", id);
        user.addRole(new Role(roleName));
        return user;
    }

    @TestConfiguration
    static class TestControllerConfig {
        @Bean
        ProtectedTestController protectedTestController() {
            return new ProtectedTestController();
        }
    }

    @RestController
    static class ProtectedTestController {
        @GetMapping("/test-auth/protected")
        String protectedEndpoint(@AuthenticationPrincipal UserPrincipal principal) {
            return principal.getId() + ":" + principal.getEmail();
        }

        @GetMapping("/test-auth/admin-only")
        @PreAuthorize("hasRole('ADMIN')")
        String adminOnly() {
            return "ok-admin";
        }
    }
}
