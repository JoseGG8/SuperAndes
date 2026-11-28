package co.superandes.pos.dto;

import co.superandes.pos.domain.Branch;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Representación pública de una sucursal.
 */
@Schema(description = "Información de una sucursal")
public record BranchResponse(
        @Schema(description = "Identificador único", example = "1")
        Long id,
        @Schema(description = "Nombre de la sucursal", example = "Sede Centro")
        String name,
        @Schema(description = "Ciudad", example = "Bogotá")
        String city
) {
    public static BranchResponse from(Branch branch) {
        return new BranchResponse(branch.getId(), branch.getName(), branch.getCity());
    }
}
