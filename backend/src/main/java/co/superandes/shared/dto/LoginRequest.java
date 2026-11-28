package co.superandes.shared.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Credenciales de entrada para iniciar sesión en {@code POST /auth/login}.
 */
@Schema(description = "Credenciales de acceso")
public record LoginRequest(
        @Schema(description = "Correo electrónico registrado", example = "admin@superandes.co")
        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El formato del correo no es válido")
        String email,

        @Schema(description = "Contraseña del usuario", example = "Admin123!")
        @NotBlank(message = "La contraseña es obligatoria")
        String password
) {
}
