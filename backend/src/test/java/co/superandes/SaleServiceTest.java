package co.superandes;

import co.superandes.crm.dto.CustomerResponse;
import co.superandes.crm.service.CustomerService;
import co.superandes.pos.domain.Branch;
import co.superandes.pos.domain.Sale;
import co.superandes.pos.dto.SaleItemRequest;
import co.superandes.pos.dto.SaleRequest;
import co.superandes.pos.dto.SaleResponse;
import co.superandes.pos.repository.SaleRepository;
import co.superandes.pos.service.BranchService;
import co.superandes.pos.service.SaleService;
import co.superandes.scm.dto.ProductResponse;
import co.superandes.scm.service.InventoryService;
import co.superandes.scm.service.ProductService;
import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SaleServiceTest {

    @Mock
    private SaleRepository saleRepository;

    @Mock
    private BranchService branchService;

    @Mock
    private CustomerService customerService;

    @Mock
    private ProductService productService;

    @Mock
    private InventoryService inventoryService;

    private SaleService saleService;

    @BeforeEach
    void setUp() {
        saleService = new SaleService(saleRepository, branchService, customerService, productService, inventoryService);
    }

    @Test
    void createSaleDeductsStockCalculatesTotalAndSnapshotsCostAndPrice() {
        Branch branch = branch(1L, "Sede Centro", "Bogotá");
        CustomerResponse customer = new CustomerResponse(
                5L, "Camila Restrepo", "CC-10000001", "camila@clientes.example", Instant.now());
        ProductResponse p1 = product(1L, "Arroz 1kg", "3200.00", "4500.00");
        ProductResponse p2 = product(2L, "Aceite 1L", "8500.00", "11900.00");

        when(branchService.findEntityOrThrow(1L)).thenReturn(branch);
        when(customerService.getById(5L)).thenReturn(customer);
        when(productService.getActiveById(1L)).thenReturn(p1);
        when(productService.getActiveById(2L)).thenReturn(p2);
        when(saleRepository.save(any(Sale.class))).thenAnswer(inv -> {
            Sale saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 401L);
            return saved;
        });

        SaleRequest request = new SaleRequest(1L, 5L, List.of(
                new SaleItemRequest(1L, 2),
                new SaleItemRequest(2L, 1)
        ));

        SaleResponse response = saleService.create(request, 2L);

        // 2 * 4500.00 + 1 * 11900.00 = 20900.00
        assertEquals(401L, response.id());
        assertEquals(new BigDecimal("20900.00"), response.total());
        assertEquals("Camila Restrepo", response.customerName());
        assertEquals(2L, response.userId());
        assertEquals(2, response.items().size());

        verify(inventoryService).decreaseStock(1L, 1L, 2);
        verify(inventoryService).decreaseStock(2L, 1L, 1);

        ArgumentCaptor<Sale> captor = ArgumentCaptor.forClass(Sale.class);
        verify(saleRepository).save(captor.capture());
        assertEquals(new BigDecimal("3200.00"), captor.getValue().getItems().get(0).getUnitCost());
        assertEquals(new BigDecimal("4500.00"), captor.getValue().getItems().get(0).getUnitPrice());
    }

    @Test
    void createSaleWithoutCustomerAndAggregatingDuplicateProductLines() {
        Branch branch = branch(1L, "Sede Centro", "Bogotá");
        ProductResponse p1 = product(1L, "Arroz 1kg", "3200.00", "4500.00");

        when(branchService.findEntityOrThrow(1L)).thenReturn(branch);
        when(productService.getActiveById(1L)).thenReturn(p1);
        when(saleRepository.save(any(Sale.class))).thenAnswer(inv -> {
            Sale saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 402L);
            return saved;
        });

        SaleRequest request = new SaleRequest(1L, null, List.of(
                new SaleItemRequest(1L, 2),
                new SaleItemRequest(1L, 3)
        ));

        SaleResponse response = saleService.create(request, 1L);

        assertNull(response.customerId());
        assertNull(response.customerName());
        assertEquals(new BigDecimal("22500.00"), response.total());
        assertEquals(1, response.items().size());
        verify(inventoryService).decreaseStock(1L, 1L, 5);
        verifyNoInteractions(customerService);
    }

    @Test
    void createSaleFailsWithoutSavingWhenStockIsInsufficient() {
        Branch branch = branch(1L, "Sede Centro", "Bogotá");
        ProductResponse p1 = product(1L, "Arroz 1kg", "3200.00", "4500.00");
        ProductResponse p2 = product(17L, "Detergente 2L", "14200.00", "19900.00");

        when(branchService.findEntityOrThrow(1L)).thenReturn(branch);
        when(productService.getActiveById(1L)).thenReturn(p1);
        when(productService.getActiveById(17L)).thenReturn(p2);
        doNothing().when(inventoryService).decreaseStock(1L, 1L, 1);
        doThrow(new BusinessRuleException("Stock insuficiente"))
                .when(inventoryService).decreaseStock(17L, 1L, 3);

        SaleRequest request = new SaleRequest(1L, null, List.of(
                new SaleItemRequest(1L, 1),
                new SaleItemRequest(17L, 3)
        ));

        assertThrows(BusinessRuleException.class, () -> saleService.create(request, 1L));
        verify(saleRepository, never()).save(any());
    }

    @Test
    void createSaleFailsWhenProductInactiveOrCustomerMissing() {
        Branch branch = branch(1L, "Sede Centro", "Bogotá");
        when(branchService.findEntityOrThrow(1L)).thenReturn(branch);
        when(productService.getActiveById(8L))
                .thenThrow(new BusinessRuleException("Producto inactivo"));

        assertThrows(BusinessRuleException.class, () -> saleService.create(
                new SaleRequest(1L, null, List.of(new SaleItemRequest(8L, 1))), 1L));
        verify(inventoryService, never()).decreaseStock(any(), any(), org.mockito.ArgumentMatchers.anyInt());
        verify(saleRepository, never()).save(any());

        when(customerService.getById(999L)).thenThrow(new ResourceNotFoundException("Cliente no encontrado"));
        assertThrows(ResourceNotFoundException.class, () -> saleService.create(
                new SaleRequest(1L, 999L, List.of(new SaleItemRequest(1L, 1))), 1L));
        verify(saleRepository, never()).save(any());
    }

    private static Branch branch(Long id, String name, String city) {
        Branch branch = new Branch(name, city);
        ReflectionTestUtils.setField(branch, "id", id);
        return branch;
    }

    private static ProductResponse product(Long id, String name, String cost, String price) {
        return new ProductResponse(
                id, name, "Granos", new BigDecimal(cost), new BigDecimal(price),
                10, 1L, "Proveedor", true
        );
    }
}
