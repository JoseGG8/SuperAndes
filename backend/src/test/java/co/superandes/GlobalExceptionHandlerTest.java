package co.superandes;

import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.exception.ConflictException;
import co.superandes.shared.exception.GlobalExceptionHandler;
import co.superandes.shared.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.DummyErrorController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, GlobalExceptionHandlerTest.Config.class})
class GlobalExceptionHandlerTest {

    private final MockMvc mockMvc;

    @Autowired
    GlobalExceptionHandlerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void returns404OnResourceNotFound() throws Exception {
        mockMvc.perform(get("/test-errors/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Producto no encontrado"))
                .andExpect(jsonPath("$.path").value("/test-errors/not-found"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void returns400OnBusinessRuleException() throws Exception {
        mockMvc.perform(get("/test-errors/business"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Stock insuficiente"))
                .andExpect(jsonPath("$.path").value("/test-errors/business"));
    }

    @Test
    void returns409OnConflictException() throws Exception {
        mockMvc.perform(get("/test-errors/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Documento ya registrado"));
    }

    @Test
    void returns400WithFieldErrorsOnValidationFailure() throws Exception {
        mockMvc.perform(post("/test-errors/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.quantity").isNotEmpty());
    }

    @Test
    void returns403OnAccessDenied() throws Exception {
        mockMvc.perform(get("/test-errors/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void returns500WithoutLeakingInternalDetail() throws Exception {
        mockMvc.perform(get("/test-errors/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message", containsString("error interno")));
    }

    @Test
    void returns404OnUnknownRoute() throws Exception {
        mockMvc.perform(get("/ventas/"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/ventas/"));
    }

    @Test
    void returns405OnUnsupportedHttpMethod() throws Exception {
        mockMvc.perform(post("/test-errors/not-found"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("Method Not Allowed"))
                .andExpect(jsonPath("$.path").value("/test-errors/not-found"));
    }

    @TestConfiguration
    static class Config {
        @Bean
        DummyErrorController dummyErrorController() {
            return new DummyErrorController();
        }
    }

    record SampleInput(
            @NotBlank(message = "El nombre es obligatorio") String name,
            @Positive(message = "La cantidad debe ser positiva") int quantity
    ) {}

    @RestController
    static class DummyErrorController {
        @GetMapping("/test-errors/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Producto no encontrado");
        }

        @GetMapping("/test-errors/business")
        void business() {
            throw new BusinessRuleException("Stock insuficiente");
        }

        @GetMapping("/test-errors/conflict")
        void conflict() {
            throw new ConflictException("Documento ya registrado");
        }

        @PostMapping("/test-errors/validate")
        void validate(@Valid @RequestBody SampleInput input) {
        }

        @GetMapping("/test-errors/forbidden")
        void forbidden() {
            throw new AccessDeniedException("Denied");
        }

        @GetMapping("/test-errors/unexpected")
        void unexpected() {
            throw new RuntimeException("Secret DB stacktrace detail");
        }
    }
}
