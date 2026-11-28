package co.superandes.shared.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Respuesta pública del endpoint de salud del servicio.
 */
@Schema(description = "Estado operativo del servicio backend")
public record HealthResponse(
        @Schema(description = "Estado del servicio", example = "UP")
        String status,
        @Schema(description = "Nombre de la aplicación", example = "backend")
        String service,
        @Schema(description = "Marca temporal UTC de la verificación")
        Instant timestamp
) {
}
