package co.superandes.dashboard.dto;

/**
 * Producto activo con rotación inferior al umbral en la ventana de 30 días y su stock consolidado actual.
 */
public record LowTurnoverProductPoint(
        Long productId,
        String productName,
        String category,
        long unitsSold,
        long totalStock
) {
}
