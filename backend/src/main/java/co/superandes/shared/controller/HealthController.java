package co.superandes.shared.controller;

import co.superandes.shared.dto.HealthResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * Controlador público para verificación de disponibilidad del servicio.
 */
@RestController
@Tag(name = "Sistema", description = "Endpoints de estado del servicio")
public class HealthController {

    private final String applicationName;

    public HealthController(@Value("${spring.application.name:backend}") String applicationName) {
        this.applicationName = applicationName;
    }

    @GetMapping("/health")
    @Operation(
            summary = "Estado del servicio",
            description = "Endpoint público para monitoreo y comprobación de disponibilidad."
    )
    public ResponseEntity<HealthResponse> health() {
        return ResponseEntity.ok(new HealthResponse("UP", applicationName, Instant.now()));
    }
}
