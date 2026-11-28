package co.superandes.shared.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Respuesta emitida al autenticar un usuario mediante {@code POST /auth/login}.
 */
@Schema(description = "Token JWT emitido e información básica de sesión")
public record LoginResponse(
        @Schema(description = "Token JWT firmado")
        String token,
        @Schema(description = "Tipo de esquema de autorización", example = "Bearer")
        String tokenType,
        @Schema(description = "Vigencia del token en milisegundos", example = "86400000")
        long expiresInMs,
        @Schema(description = "Correo del usuario autenticado", example = "admin@superandes.co")
        String email,
        @Schema(description = "Roles asignados al usuario", example = "[\"ADMIN\"]")
        List<String> roles
) {
}
