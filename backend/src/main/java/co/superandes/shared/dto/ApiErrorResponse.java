package co.superandes.shared.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Map;

/**
 * Formato uniforme de error JSON devuelto por el manejador global de excepciones.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Estructura estándar de respuesta de error")
public record ApiErrorResponse(
        @Schema(description = "Marca temporal UTC del error")
        Instant timestamp,
        @Schema(description = "Código HTTP", example = "400")
        int status,
        @Schema(description = "Nombre del estado HTTP", example = "Bad Request")
        String error,
        @Schema(description = "Mensaje descriptivo del error")
        String message,
        @Schema(description = "Ruta de la petición", example = "/ventas")
        String path,
        @Schema(description = "Errores de validación por campo cuando aplica")
        Map<String, String> fieldErrors
) {
    public ApiErrorResponse(Instant timestamp, int status, String error, String message, String path) {
        this(timestamp, status, error, message, path, null);
    }
}
