package co.superandes;

import co.superandes.crm.service.CustomerService;
import co.superandes.pos.controller.PosReportController;
import co.superandes.pos.domain.Branch;
import co.superandes.pos.domain.Sale;
import co.superandes.pos.dto.BranchResponse;
import co.superandes.pos.repository.SaleRepository;
import co.superandes.pos.service.BranchService;
import co.superandes.pos.service.SaleService;
import co.superandes.scm.controller.ScmReportController;
import co.superandes.scm.domain.Inventory;
import co.superandes.scm.domain.Product;
import co.superandes.scm.domain.Supplier;
import co.superandes.scm.repository.InventoryAdjustmentRepository;
import co.superandes.scm.repository.InventoryRepository;
import co.superandes.scm.service.InventoryService;
import co.superandes.scm.service.ProductService;
import co.superandes.shared.config.SecurityConfig;
import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.exception.GlobalExceptionHandler;
import co.superandes.shared.exception.ResourceNotFoundException;
import co.superandes.shared.service.JwtService;
import co.superandes.shared.service.UserPrincipal;
import co.superandes.shared.util.CsvExportUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ScmReportController.class, PosReportController.class})
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class ReportExportTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private InventoryService inventoryService;

    @MockitoBean
    private SaleService saleService;

    @Autowired
    ReportExportTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void csvExportUtilAddsBomEscapesQuotesAndNeutralizesFormulas() {
        byte[] bytes = CsvExportUtil.toCsvBytes(
                List.of("col1", "col2"),
                List.of(List.of("=SUM(A1)", "Café, \"Especial\""))
        );

        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);

        String text = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        assertTrue(text.contains("col1,col2\r\n"));
        assertTrue(text.contains("'=SUM(A1),\"Café, \"\"Especial\"\"\"\r\n"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void criticalInventoryCsvIncludesOutOfStockAndBelowMinimum() {
        InventoryRepository invRepo = mock(InventoryRepository.class);
        InventoryAdjustmentRepository adjRepo = mock(InventoryAdjustmentRepository.class);
        ProductService prodService = mock(ProductService.class);
        BranchService branchService = mock(BranchService.class);

        Supplier supplier = new Supplier("Proveedor", "contacto@example");
        ReflectionTestUtils.setField(supplier, "id", 1L);
        Product p1 = new Product("Detergente 2L", "Aseo", new BigDecimal("14200"), new BigDecimal("19900"), 15, supplier);
        ReflectionTestUtils.setField(p1, "id", 17L);
        Product p2 = new Product("Arroz 1kg", "Granos", new BigDecimal("3200"), new BigDecimal("4500"), 25, supplier);
        ReflectionTestUtils.setField(p2, "id", 1L);

        Inventory inv1 = new Inventory(p1, 1L, 0);
        Inventory inv2 = new Inventory(p2, 1L, 10);

        when(branchService.mapAllById()).thenReturn(Map.of(1L, new BranchResponse(1L, "Sede Centro", "Bogotá")));
        when(invRepo.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(inv1, inv2));

        InventoryService service = new InventoryService(invRepo, adjRepo, prodService, branchService);
        byte[] csv = service.exportCriticalInventoryCsv(null);
        String text = new String(csv, 3, csv.length - 3, StandardCharsets.UTF_8);

        assertTrue(text.contains("producto_id,producto,categoria,sucursal,cantidad_actual,stock_minimo,faltante,estado"));
        assertTrue(text.contains("17,Detergente 2L,Aseo,Sede Centro,0,15,15,AGOTADO"));
        assertTrue(text.contains("1,Arroz 1kg,Granos,Sede Centro,10,25,15,BAJO_MINIMO"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void salesByBranchCsvAggregatesBranchesIncludingZeroSalesBranches() {
        SaleRepository saleRepo = mock(SaleRepository.class);
        BranchService branchService = mock(BranchService.class);
        CustomerService customerService = mock(CustomerService.class);
        ProductService productService = mock(ProductService.class);
        InventoryService invService = mock(InventoryService.class);

        Branch centro = new Branch("Sede Centro", "Bogotá");
        ReflectionTestUtils.setField(centro, "id", 1L);
        Sale s1 = new Sale(centro, null, 1L, Instant.now(), new BigDecimal("4500.00"));
        Sale s2 = new Sale(centro, null, 1L, Instant.now(), new BigDecimal("11900.00"));

        when(saleRepo.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(s1, s2));
        when(branchService.list()).thenReturn(List.of(
                new BranchResponse(1L, "Sede Centro", "Bogotá"),
                new BranchResponse(2L, "Sede Norte", "Bogotá")
        ));

        SaleService service = new SaleService(saleRepo, branchService, customerService, productService, invService);
        byte[] csv = service.exportSalesByBranchCsv(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 28), null);
        String text = new String(csv, 3, csv.length - 3, StandardCharsets.UTF_8);

        assertTrue(text.contains("1,Sede Centro,Bogotá,2026-11-01,2026-11-28,2,16400.00"));
        assertTrue(text.contains("2,Sede Norte,Bogotá,2026-11-01,2026-11-28,0,0.00"));

        assertThrows(BusinessRuleException.class, () ->
                service.exportSalesByBranchCsv(LocalDate.of(2026, 11, 29), LocalDate.of(2026, 11, 1), null));
    }

    @Test
    void reportEndpointsRequireAuthAndReturnCsvAttachmentHeaders() throws Exception {
        mockMvc.perform(get("/reportes/inventario-critico"))
                .andExpect(status().isUnauthorized());

        String token = jwtService.generateToken(new UserPrincipal(
                2L, "gerente@superandes.co", "", List.of(new SimpleGrantedAuthority("ROLE_GERENTE"))
        ));

        byte[] sampleInventoryCsv = CsvExportUtil.toCsvBytes(
                List.of("producto_id", "producto"), List.of(List.of("1", "Arroz 1kg")));
        when(inventoryService.exportCriticalInventoryCsv(1L)).thenReturn(sampleInventoryCsv);

        mockMvc.perform(get("/reportes/inventario-critico")
                        .param("sucursalId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("text/csv")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inventario_critico.csv")))
                .andExpect(content().string(containsString("Arroz 1kg")));

        byte[] sampleSalesCsv = CsvExportUtil.toCsvBytes(
                List.of("sucursal", "total_ventas_cop"), List.of(List.of("Sede Centro", "16400.00")));
        when(saleService.exportSalesByBranchCsv(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 28), null))
                .thenReturn(sampleSalesCsv);

        mockMvc.perform(get("/reportes/ventas-sucursal")
                        .param("desde", "2026-11-01")
                        .param("hasta", "2026-11-28")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("text/csv")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("ventas_por_sucursal.csv")))
                .andExpect(content().string(containsString("16400.00")));

        when(inventoryService.exportCriticalInventoryCsv(99L))
                .thenThrow(new ResourceNotFoundException("Sucursal no encontrada con id: 99"));
        mockMvc.perform(get("/reportes/inventario-critico")
                        .param("sucursalId", "99")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }
}
