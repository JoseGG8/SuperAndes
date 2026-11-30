package co.superandes.ai.dto;

/**
 * Parámetros opcionales para ejecutar el análisis de reposición del Agente de Inventario.
 */
public record InventoryAnalysisRequest(
        Long sucursalId,
        Integer diasCoberturaObjetivo
) {
}
