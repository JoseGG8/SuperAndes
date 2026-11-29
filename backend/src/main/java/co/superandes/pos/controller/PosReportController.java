package co.superandes.pos.controller;

import co.superandes.pos.service.SaleService;
import co.superandes.shared.util.CsvExportUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Exportación de reportes CSV del módulo POS.
 */
@RestController
@RequestMapping("/reportes")
@Tag(name = "Reportes", description = "Exportación de reportes CSV")
public class PosReportController {

    private final SaleService saleService;

    public PosReportController(SaleService saleService) {
        this.saleService = saleService;
    }

    @GetMapping(value = "/ventas-sucursal", produces = "text/csv")
    @Operation(
            summary = "Descargar CSV de ventas por sucursal",
            description = "Exporta cantidad de ventas y monto total por sucursal en formato CSV.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Archivo CSV generado"),
            @ApiResponse(responseCode = "400", description = "Rango de fechas inválido"),
            @ApiResponse(responseCode = "404", description = "Sucursal no encontrada")
    })
    public ResponseEntity<byte[]> exportSalesByBranch(
            @Parameter(description = "Fecha inicial (YYYY-MM-DD, opcional)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @Parameter(description = "Fecha final inclusiva (YYYY-MM-DD, opcional)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @Parameter(description = "Filtrar por id de sucursal (opcional)")
            @RequestParam(required = false) Long sucursalId) {
        byte[] csv = saleService.exportSalesByBranchCsv(desde, hasta, sucursalId);
        return CsvExportUtil.csvAttachment("ventas_por_sucursal.csv", csv);
    }
}
