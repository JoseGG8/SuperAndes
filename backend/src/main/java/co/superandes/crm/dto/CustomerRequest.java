package co.superandes.crm.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Datos de entrada para registrar un cliente en el CRM.
 */
@Schema(description = "Datos de creación de cliente")
public record CustomerRequest(
        @Schema(description = "Nombre completo del cliente", example = "Camila Restrepo")
        @NotBlank(message = "El nombre del cliente es obligatorio")
        @Size(max = 150, message = "El nombre no puede superar 150 caracteres")
        String name,

        @Schema(description = "Documento único de identificación", example = "CC-10000031")
        @NotBlank(message = "El documento del cliente es obligatorio")
        @Size(max = 50, message = "El documento no puede superar 50 caracteres")
        String document,

        @Schema(description = "Correo electrónico obligatorio", example = "camila@clientes.example")
        @NotBlank(message = "El correo electrónico es obligatorio")
        @Email(message = "El formato del correo electrónico no es válido")
        @Size(max = 150, message = "El correo electrónico no puede superar 150 caracteres")
        String email
) {
}
