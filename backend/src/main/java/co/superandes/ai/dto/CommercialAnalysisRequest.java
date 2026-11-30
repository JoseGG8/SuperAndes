package co.superandes.ai.dto;

import java.time.LocalDate;

/**
 * Filtros opcionales para ejecutar el análisis del Agente Comercial.
 */
public record CommercialAnalysisRequest(
        LocalDate desde,
        LocalDate hasta,
        Long sucursalId,
        String categoria,
        Integer diasTendencia,
        Integer umbralBajaRotacion
) {
}
