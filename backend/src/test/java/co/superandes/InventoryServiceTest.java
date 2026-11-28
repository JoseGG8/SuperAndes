package co.superandes;

import co.superandes.pos.dto.BranchResponse;
import co.superandes.pos.service.BranchService;
import co.superandes.scm.domain.Inventory;
import co.superandes.scm.domain.InventoryAdjustment;
import co.superandes.scm.domain.Product;
import co.superandes.scm.domain.Supplier;
import co.superandes.scm.dto.InventoryAdjustmentRequest;
import co.superandes.scm.dto.InventoryAdjustmentResponse;
import co.superandes.scm.dto.InventoryResponse;
import co.superandes.scm.repository.InventoryAdjustmentRepository;
import co.superandes.scm.repository.InventoryRepository;
import co.superandes.scm.service.InventoryService;
import co.superandes.scm.service.ProductService;
import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private InventoryAdjustmentRepository adjustmentRepository;

    @Mock
    private ProductService productService;

    @Mock
    private BranchService branchService;

    private InventoryService inventoryService;

    @BeforeEach
    void setUp() {
        inventoryService = new InventoryService(inventoryRepository, adjustmentRepository, productService, branchService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listMapsInventoryAndFlagsBelowMinimum() {
        Product product = sampleProduct(1L, "Arroz 1kg", 25);
        Inventory inv = new Inventory(product, 1L, 10);
        ReflectionTestUtils.setField(inv, "id", 100L);

        when(branchService.mapAllById()).thenReturn(Map.of(1L, new BranchResponse(1L, "Sede Centro", "Bogotá")));
        when(inventoryRepository.findAll(any(Specification.class), eq(Sort.by(Sort.Direction.ASC, "branchId", "id"))))
                .thenReturn(List.of(inv));

        List<InventoryResponse> result = inventoryService.list(1L, null, true);

        assertEquals(1, result.size());
        assertEquals("Sede Centro", result.getFirst().branchName());
        assertTrue(result.getFirst().belowMinimum());
    }

    @Test
    void adjustPositiveCreatesInventoryRowWhenMissingAndLogsAdjustment() {
        Product product = sampleProduct(1L, "Arroz 1kg", 25);
        when(productService.findEntityOrThrow(1L)).thenReturn(product);
        when(branchService.getById(2L)).thenReturn(new BranchResponse(2L, "Sede Norte", "Bogotá"));
        when(inventoryRepository.adjustStockAtomically(1L, 2L, 15)).thenReturn(0);
        when(adjustmentRepository.save(any(InventoryAdjustment.class))).thenAnswer(inv -> {
            InventoryAdjustment adj = inv.getArgument(0);
            ReflectionTestUtils.setField(adj, "id", 50L);
            return adj;
        });

        InventoryAdjustmentResponse response = inventoryService.adjust(
                new InventoryAdjustmentRequest(1L, 2L, 15, "  Conteo físico inicial  "),
                9L
        );

        assertEquals(50L, response.id());
        assertEquals("Conteo físico inicial", response.reason());
        assertEquals(9L, response.userId());
        verify(inventoryRepository).save(any(Inventory.class));
        verify(adjustmentRepository).save(any(InventoryAdjustment.class));
    }

    @Test
    void adjustNegativeFailsAtomicallyWhenInsufficientStock() {
        Product product = sampleProduct(1L, "Arroz 1kg", 25);
        when(productService.findEntityOrThrow(1L)).thenReturn(product);
        when(branchService.getById(1L)).thenReturn(new BranchResponse(1L, "Sede Centro", "Bogotá"));
        when(inventoryRepository.adjustStockAtomically(1L, 1L, -20)).thenReturn(0);

        assertThrows(BusinessRuleException.class, () -> inventoryService.adjust(
                new InventoryAdjustmentRequest(1L, 1L, -20, "Merma"),
                1L
        ));

        verify(adjustmentRepository, never()).save(any());
        verify(inventoryRepository, never()).save(any());
    }

    @Test
    void adjustZeroDeltaAndMissingEntitiesThrowExpectedExceptions() {
        assertThrows(BusinessRuleException.class, () -> inventoryService.adjust(
                new InventoryAdjustmentRequest(1L, 1L, 0, "Sin cambio"),
                1L
        ));

        when(productService.findEntityOrThrow(999L))
                .thenThrow(new ResourceNotFoundException("Producto no encontrado"));
        assertThrows(ResourceNotFoundException.class, () -> inventoryService.adjust(
                new InventoryAdjustmentRequest(999L, 1L, 5, "Ingreso"),
                1L
        ));
    }

    @Test
    void decreaseAndIncreaseStockEnforcePositiveQuantityAndAtomicUpdate() {
        assertThrows(BusinessRuleException.class, () -> inventoryService.decreaseStock(1L, 1L, 0));
        when(inventoryRepository.adjustStockAtomically(1L, 1L, -5)).thenReturn(0);
        assertThrows(BusinessRuleException.class, () -> inventoryService.decreaseStock(1L, 1L, 5));

        when(inventoryRepository.adjustStockAtomically(1L, 1L, -3)).thenReturn(1);
        inventoryService.decreaseStock(1L, 1L, 3);

        Product product = sampleProduct(1L, "Arroz 1kg", 25);
        when(productService.findEntityOrThrow(1L)).thenReturn(product);
        when(inventoryRepository.adjustStockAtomically(1L, 1L, 10)).thenReturn(1);
        inventoryService.increaseStock(1L, 1L, 10);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listAdjustmentsReturnsHistorySortedByDateDesc() {
        Product product = sampleProduct(1L, "Arroz 1kg", 25);
        InventoryAdjustment adj = new InventoryAdjustment(product, 1L, -2, "Daño", 1L, Instant.now());
        ReflectionTestUtils.setField(adj, "id", 12L);

        when(branchService.mapAllById()).thenReturn(Map.of(1L, new BranchResponse(1L, "Sede Centro", "Bogotá")));
        when(adjustmentRepository.findAll(any(Specification.class), eq(Sort.by(Sort.Direction.DESC, "date", "id"))))
                .thenReturn(List.of(adj));

        List<InventoryAdjustmentResponse> history = inventoryService.listAdjustments(1L, null);
        assertEquals(1, history.size());
        assertEquals(-2, history.getFirst().delta());
        assertEquals("Sede Centro", history.getFirst().branchName());
    }

    private static Product sampleProduct(Long id, String name, int minStock) {
        Supplier supplier = new Supplier("Proveedor", "contacto@example");
        ReflectionTestUtils.setField(supplier, "id", 1L);
        Product product = new Product(name, "Granos", new BigDecimal("2000.00"), new BigDecimal("3000.00"), minStock, supplier);
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }
}
