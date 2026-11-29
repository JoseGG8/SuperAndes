package co.superandes.scm.controller;

import co.superandes.scm.service.InventoryService;
import co.superandes.shared.util.CsvExportUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exportación de reportes CSV del módulo SCM.
 */
@RestController
@RequestMapping("/reportes")
@Tag(name = "Reportes", description = "Exportación de reportes CSV")
public class ScmReportController {

    private final InventoryService inventoryService;

    public ScmReportController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping(value = "/inventario-critico", produces = "text/csv")
    @Operation(
            summary = "Descargar CSV de inventario crítico",
            description = "Exporta productos activos con stock en cero o por debajo del stock mínimo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Archivo CSV generado"),
            @ApiResponse(responseCode = "404", description = "Sucursal no encontrada")
    })
    public ResponseEntity<byte[]> exportCriticalInventory(
            @Parameter(description = "Filtrar por id de sucursal (opcional)")
            @RequestParam(required = false) Long sucursalId) {
        byte[] csv = inventoryService.exportCriticalInventoryCsv(sucursalId);
        return CsvExportUtil.csvAttachment("inventario_critico.csv", csv);
    }
}
