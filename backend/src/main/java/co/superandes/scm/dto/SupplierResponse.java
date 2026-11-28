package co.superandes.scm.dto;

import co.superandes.scm.domain.Supplier;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Representación pública de un proveedor para respuestas de la API.
 */
@Schema(description = "Información de un proveedor")
public record SupplierResponse(
        @Schema(description = "Identificador único", example = "1")
        Long id,
        @Schema(description = "Nombre comercial o razón social", example = "Alimentos del Valle S.A.S.")
        String name,
        @Schema(description = "Dato de contacto", example = "compras@alimentosvalle.example")
        String contact,
        @Schema(description = "Indica si el proveedor está activo", example = "true")
        Boolean active
) {
    public static SupplierResponse from(Supplier supplier) {
        return new SupplierResponse(
                supplier.getId(),
                supplier.getName(),
                supplier.getContact(),
                supplier.getActive()
        );
    }
}
