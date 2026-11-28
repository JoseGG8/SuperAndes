package co.superandes.crm.dto;

import co.superandes.crm.domain.Customer;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Representación pública de un cliente del CRM.
 */
@Schema(description = "Información de un cliente")
public record CustomerResponse(
        @Schema(description = "Identificador único", example = "1")
        Long id,
        @Schema(description = "Nombre completo", example = "Camila Restrepo")
        String name,
        @Schema(description = "Documento único", example = "CC-10000001")
        String document,
        @Schema(description = "Correo electrónico", example = "cliente01@clientes.example")
        String email,
        @Schema(description = "Fecha y hora UTC de registro")
        Instant registeredAt
) {
    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getName(),
                customer.getDocument(),
                customer.getEmail(),
                customer.getRegisteredAt()
        );
    }
}
