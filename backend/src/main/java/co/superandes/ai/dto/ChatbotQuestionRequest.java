package co.superandes.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/**
 * Pregunta en lenguaje natural y filtros opcionales para consultar el chatbot de SuperAndes (F4-07).
 */
@Schema(description = "Consulta en lenguaje natural para el chatbot sobre datos reales del ERP")
public record ChatbotQuestionRequest(
        @Schema(description = "Pregunta del usuario en español", example = "¿Cuáles son los productos con mayor riesgo de agotamiento?")
        @NotBlank(message = "La pregunta es obligatoria")
        String pregunta,

        @Schema(description = "Fecha inicial opcional (YYYY-MM-DD)", example = "2026-11-01")
        LocalDate desde,

        @Schema(description = "Fecha final opcional (YYYY-MM-DD)", example = "2026-11-30")
        LocalDate hasta,

        @Schema(description = "Identificador opcional de sucursal", example = "1")
        Long sucursalId,

        @Schema(description = "Categoría opcional de producto", example = "Bebidas")
        String categoria
) {
}
