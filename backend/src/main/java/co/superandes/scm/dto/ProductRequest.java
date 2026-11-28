package co.superandes.scm.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Datos de entrada para crear o actualizar un producto del catálogo.
 */
@Schema(description = "Datos de creación o actualización de producto")
public record ProductRequest(
        @Schema(description = "Nombre del producto", example = "Arroz Blanco Premium 1kg")
        @NotBlank(message = "El nombre del producto es obligatorio")
        @Size(max = 150, message = "El nombre del producto no puede superar 150 caracteres")
        String name,

        @Schema(description = "Categoría del producto", example = "Granos y Despensa")
        @NotBlank(message = "La categoría del producto es obligatoria")
        @Size(max = 100, message = "La categoría no puede superar 100 caracteres")
        String category,

        @Schema(description = "Costo unitario actual (no negativo)", example = "3200.00")
        @NotNull(message = "El costo es obligatorio")
        @DecimalMin(value = "0.00", message = "El costo no puede ser negativo")
        @Digits(integer = 10, fraction = 2, message = "El costo debe tener máximo 10 enteros y 2 decimales")
        BigDecimal cost,

        @Schema(description = "Precio de venta unitario (mayor a cero)", example = "4500.00")
        @NotNull(message = "El precio es obligatorio")
        @DecimalMin(value = "0.01", message = "El precio debe ser mayor a cero")
        @Digits(integer = 10, fraction = 2, message = "El precio debe tener máximo 10 enteros y 2 decimales")
        BigDecimal price,

        @Schema(description = "Stock mínimo por sucursal", example = "25")
        @NotNull(message = "El stock mínimo es obligatorio")
        @Min(value = 0, message = "El stock mínimo no puede ser negativo")
        Integer minStock,

        @Schema(description = "Identificador del proveedor principal", example = "1")
        @NotNull(message = "El proveedor es obligatorio")
        @Positive(message = "El identificador del proveedor debe ser positivo")
        Long supplierId
) {
}
