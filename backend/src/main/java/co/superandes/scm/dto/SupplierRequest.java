package co.superandes.scm.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Datos de entrada para crear o actualizar un proveedor.
 */
@Schema(description = "Datos de creación o actualización de proveedor")
public record SupplierRequest(
        @Schema(description = "Nombre comercial o razón social", example = "Distribuidora Andina S.A.S.")
        @NotBlank(message = "El nombre del proveedor es obligatorio")
        @Size(max = 150, message = "El nombre del proveedor no puede superar 150 caracteres")
        String name,

        @Schema(description = "Correo o dato de contacto del proveedor", example = "ventas@andina.example")
        @NotBlank(message = "El contacto del proveedor es obligatorio")
        @Size(max = 200, message = "El contacto del proveedor no puede superar 200 caracteres")
        String contact
) {
}
