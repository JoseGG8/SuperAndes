package co.superandes;

import co.superandes.pos.dto.BranchResponse;
import co.superandes.pos.service.BranchService;
import co.superandes.scm.domain.Product;
import co.superandes.scm.domain.PurchaseOrder;
import co.superandes.scm.domain.PurchaseOrderItem;
import co.superandes.scm.domain.PurchaseOrderStatus;
import co.superandes.scm.domain.Supplier;
import co.superandes.scm.dto.PurchaseOrderItemRequest;
import co.superandes.scm.dto.PurchaseOrderRequest;
import co.superandes.scm.dto.PurchaseOrderResponse;
import co.superandes.scm.repository.PurchaseOrderRepository;
import co.superandes.scm.service.InventoryService;
import co.superandes.scm.service.ProductService;
import co.superandes.scm.service.PurchaseOrderService;
import co.superandes.scm.service.SupplierService;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PurchaseOrderServiceTest {

    @Mock
    private PurchaseOrderRepository purchaseOrderRepository;
    @Mock
    private SupplierService supplierService;
    @Mock
    private ProductService productService;
    @Mock
    private InventoryService inventoryService;
    @Mock
    private BranchService branchService;

    private PurchaseOrderService purchaseOrderService;

    @BeforeEach
    void setUp() {
        purchaseOrderService = new PurchaseOrderService(
                purchaseOrderRepository, supplierService, productService, inventoryService, branchService);
    }

    @Test
    void createAggregatesDuplicateProductsAndSetsPendingStatus() {
        Supplier supplier = supplier(1L, "Alimentos Valle", true);
        Product product = product(10L, "Arroz 1kg", supplier, true);

        when(supplierService.findEntityOrThrow(1L)).thenReturn(supplier);
        when(branchService.getById(1L)).thenReturn(new BranchResponse(1L, "Sede Centro", "Bogotá"));
        when(productService.findEntityOrThrow(10L)).thenReturn(product);
        when(purchaseOrderRepository.save(any(PurchaseOrder.class))).thenAnswer(inv -> {
            PurchaseOrder saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 11L);
            ReflectionTestUtils.setField(saved, "createdAt", Instant.now());
            return saved;
        });

        PurchaseOrderResponse created = purchaseOrderService.create(
                new PurchaseOrderRequest(1L, 1L, LocalDate.now().plusDays(3), List.of(
                        new PurchaseOrderItemRequest(10L, 15),
                        new PurchaseOrderItemRequest(10L, 10)
                )),
                2L
        );

        assertEquals(11L, created.id());
        assertEquals(PurchaseOrderStatus.PENDIENTE, created.status());
        assertEquals(2L, created.userId());
        assertEquals(1, created.items().size());
        assertEquals(25, created.items().getFirst().quantity());
    }

    @Test
    void createValidatesPromisedDateSupplierAndProductOwnership() {
        assertThrows(BusinessRuleException.class, () -> purchaseOrderService.create(
                new PurchaseOrderRequest(1L, 1L, LocalDate.now().minusDays(1), List.of(
                        new PurchaseOrderItemRequest(10L, 5))), 1L));

        Supplier inactiveSupplier = supplier(2L, "Inactivo", false);
        when(supplierService.findEntityOrThrow(2L)).thenReturn(inactiveSupplier);
        assertThrows(BusinessRuleException.class, () -> purchaseOrderService.create(
                new PurchaseOrderRequest(2L, 1L, LocalDate.now().plusDays(2), List.of(
                        new PurchaseOrderItemRequest(10L, 5))), 1L));

        Supplier supplier1 = supplier(1L, "Alimentos Valle", true);
        Supplier supplier3 = supplier(3L, "Otro Proveedor", true);
        Product foreignProduct = product(20L, "Leche 1L", supplier3, true);
        when(supplierService.findEntityOrThrow(1L)).thenReturn(supplier1);
        when(branchService.getById(1L)).thenReturn(new BranchResponse(1L, "Sede Centro", "Bogotá"));
        when(productService.findEntityOrThrow(20L)).thenReturn(foreignProduct);

        assertThrows(BusinessRuleException.class, () -> purchaseOrderService.create(
                new PurchaseOrderRequest(1L, 1L, LocalDate.now().plusDays(2), List.of(
                        new PurchaseOrderItemRequest(20L, 5))), 1L));
        verify(purchaseOrderRepository, never()).save(any());
    }

    @Test
    void approveTransitionsOnlyFromPending() {
        PurchaseOrder pending = order(1L, PurchaseOrderStatus.PENDIENTE);
        when(purchaseOrderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(pending));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(branchService.getById(1L)).thenReturn(new BranchResponse(1L, "Sede Centro", "Bogotá"));

        PurchaseOrderResponse approved = purchaseOrderService.approve(1L);
        assertEquals(PurchaseOrderStatus.APROBADO, approved.status());

        for (PurchaseOrderStatus invalid : List.of(
                PurchaseOrderStatus.APROBADO, PurchaseOrderStatus.RECIBIDO, PurchaseOrderStatus.CANCELADO)) {
            PurchaseOrder order = order(2L, invalid);
            when(purchaseOrderRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(order));
            assertThrows(BusinessRuleException.class, () -> purchaseOrderService.approve(2L));
        }
    }

    @Test
    void receiveTransitionsOnlyFromApprovedAndIncreasesStockOnce() {
        PurchaseOrder approved = order(1L, PurchaseOrderStatus.APROBADO);
        when(purchaseOrderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(approved));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(branchService.getById(1L)).thenReturn(new BranchResponse(1L, "Sede Centro", "Bogotá"));

        PurchaseOrderResponse received = purchaseOrderService.receive(1L);
        assertEquals(PurchaseOrderStatus.RECIBIDO, received.status());
        assertNotNull(received.deliveredDate());
        verify(inventoryService).increaseStock(10L, 1L, 30);

        // Intentar recibir nuevamente debe fallar sin volver a incrementar stock
        assertThrows(BusinessRuleException.class, () -> purchaseOrderService.receive(1L));

        for (PurchaseOrderStatus invalid : List.of(PurchaseOrderStatus.PENDIENTE, PurchaseOrderStatus.CANCELADO)) {
            PurchaseOrder order = order(2L, invalid);
            when(purchaseOrderRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(order));
            assertThrows(BusinessRuleException.class, () -> purchaseOrderService.receive(2L));
        }
        verify(inventoryService, org.mockito.Mockito.times(1)).increaseStock(10L, 1L, 30);
    }

    @Test
    void cancelAllowedFromPendingAndApprovedOnlyWithoutTouchingStock() {
        when(branchService.getById(1L)).thenReturn(new BranchResponse(1L, "Sede Centro", "Bogotá"));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        PurchaseOrder pending = order(1L, PurchaseOrderStatus.PENDIENTE);
        when(purchaseOrderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(pending));
        assertEquals(PurchaseOrderStatus.CANCELADO, purchaseOrderService.cancel(1L).status());

        PurchaseOrder approved = order(2L, PurchaseOrderStatus.APROBADO);
        when(purchaseOrderRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(approved));
        assertEquals(PurchaseOrderStatus.CANCELADO, purchaseOrderService.cancel(2L).status());

        for (PurchaseOrderStatus invalid : List.of(PurchaseOrderStatus.RECIBIDO, PurchaseOrderStatus.CANCELADO)) {
            PurchaseOrder order = order(3L, invalid);
            when(purchaseOrderRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(order));
            assertThrows(BusinessRuleException.class, () -> purchaseOrderService.cancel(3L));
        }
        verifyNoInteractions(inventoryService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listAndGetByIdReturnOrdersOrThrow404() {
        PurchaseOrder order = order(5L, PurchaseOrderStatus.PENDIENTE);
        when(branchService.mapAllById()).thenReturn(Map.of(1L, new BranchResponse(1L, "Sede Centro", "Bogotá")));
        when(purchaseOrderRepository.findAll(any(Specification.class), eq(Sort.by(Sort.Direction.DESC, "createdAt", "id"))))
                .thenReturn(List.of(order));

        List<PurchaseOrderResponse> list = purchaseOrderService.list(PurchaseOrderStatus.PENDIENTE, 1L, 1L);
        assertEquals(1, list.size());
        assertEquals("Sede Centro", list.getFirst().branchName());

        when(purchaseOrderRepository.findWithDetailsById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> purchaseOrderService.getById(999L));
    }

    private static Supplier supplier(Long id, String name, boolean active) {
        Supplier supplier = new Supplier(name, "contacto@example");
        ReflectionTestUtils.setField(supplier, "id", id);
        supplier.setActive(active);
        return supplier;
    }

    private static Product product(Long id, String name, Supplier supplier, boolean active) {
        Product product = new Product(name, "Granos", new BigDecimal("2000.00"), new BigDecimal("3000.00"), 10, supplier);
        ReflectionTestUtils.setField(product, "id", id);
        product.setActive(active);
        return product;
    }

    private static PurchaseOrder order(Long id, PurchaseOrderStatus status) {
        Supplier supplier = supplier(1L, "Alimentos Valle", true);
        Product product = product(10L, "Arroz 1kg", supplier, true);
        PurchaseOrder order = new PurchaseOrder(supplier, 1L, 1L, LocalDate.now().plusDays(2));
        ReflectionTestUtils.setField(order, "id", id);
        ReflectionTestUtils.setField(order, "createdAt", Instant.now());
        order.setStatus(status);
        PurchaseOrderItem item = new PurchaseOrderItem(product, 30);
        ReflectionTestUtils.setField(item, "id", 100L);
        order.addItem(item);
        return order;
    }
}
