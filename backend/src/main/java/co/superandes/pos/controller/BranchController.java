package co.superandes.pos.controller;

import co.superandes.pos.dto.BranchResponse;
import co.superandes.pos.service.BranchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controlador REST de consulta de sucursales en el módulo POS.
 */
@RestController
@RequestMapping("/sucursales")
@Tag(name = "POS - Sucursales", description = "Consulta de sucursales disponibles")
public class BranchController {

    private final BranchService branchService;

    public BranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    @GetMapping
    @Operation(summary = "Listar sucursales", description = "Lista todas las sucursales ordenadas por identificador.")
    @ApiResponse(responseCode = "200", description = "Listado de sucursales obtenido")
    public ResponseEntity<List<BranchResponse>> list() {
        return ResponseEntity.ok(branchService.list());
    }
}
