package co.superandes;

import co.superandes.scm.domain.Product;
import co.superandes.scm.domain.Supplier;
import co.superandes.scm.dto.ProductRequest;
import co.superandes.scm.dto.ProductResponse;
import co.superandes.scm.repository.ProductRepository;
import co.superandes.scm.service.ProductService;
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
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private SupplierService supplierService;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, supplierService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listReturnsMappedProductsOrderedById() {
        Supplier supplier = supplier(1L, "Alimentos Valle", true);
        Product product = product(10L, "Arroz 1kg", "Granos", "3200.00", "4500.00", 25, supplier, true);

        when(productRepository.findAll(any(Specification.class), eq(Sort.by(Sort.Direction.ASC, "id"))))
                .thenReturn(List.of(product));

        List<ProductResponse> result = productService.list("Granos", 1L, true);

        assertEquals(1, result.size());
        assertEquals("Arroz 1kg", result.getFirst().name());
        assertEquals("Alimentos Valle", result.getFirst().supplierName());
    }

    @Test
    void createTrimsAndValidatesActiveSupplier() {
        Supplier activeSupplier = supplier(1L, "Alimentos Valle", true);
        when(supplierService.findEntityOrThrow(1L)).thenReturn(activeSupplier);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 15L);
            return saved;
        });

        ProductResponse created = productService.create(new ProductRequest(
                "  Leche 1L  ",
                "  Lácteos  ",
                new BigDecimal("3100.00"),
                new BigDecimal("4400.00"),
                30,
                1L
        ));

        assertEquals(15L, created.id());
        assertEquals("Leche 1L", created.name());
        assertEquals("Lácteos", created.category());
        assertTrue(created.active());
    }

    @Test
    void createRejectsInactiveOrMissingSupplier() {
        Supplier inactiveSupplier = supplier(2L, "Inactivo", false);
        when(supplierService.findEntityOrThrow(2L)).thenReturn(inactiveSupplier);

        assertThrows(BusinessRuleException.class, () -> productService.create(new ProductRequest(
                "Producto", "Cat", new BigDecimal("1000.00"), new BigDecimal("1500.00"), 5, 2L
        )));

        when(supplierService.findEntityOrThrow(99L))
                .thenThrow(new ResourceNotFoundException("Proveedor no encontrado"));
        assertThrows(ResourceNotFoundException.class, () -> productService.create(new ProductRequest(
                "Producto", "Cat", new BigDecimal("1000.00"), new BigDecimal("1500.00"), 5, 99L
        )));
    }

    @Test
    void updateModifiesProductFields() {
        Supplier supplier = supplier(1L, "Alimentos Valle", true);
        Product existing = product(5L, "Viejo", "Cat1", "1000.00", "1500.00", 10, supplier, true);

        when(productRepository.findWithSupplierById(5L)).thenReturn(Optional.of(existing));
        when(supplierService.findEntityOrThrow(1L)).thenReturn(supplier);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse updated = productService.update(5L, new ProductRequest(
                "Nuevo", "Cat2", new BigDecimal("1200.00"), new BigDecimal("1800.00"), 15, 1L
        ));
        assertEquals("Nuevo", updated.name());
        assertEquals("Cat2", updated.category());
        assertEquals(new BigDecimal("1800.00"), updated.price());
        verify(productRepository).save(existing);
    }

    @Test
    void deactivateSetsActiveFalse() {
        Supplier supplier = supplier(1L, "Alimentos Valle", true);
        Product existing = product(5L, "Arroz", "Granos", "1000.00", "1500.00", 10, supplier, true);
        when(productRepository.findWithSupplierById(5L)).thenReturn(Optional.of(existing));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse deactivated = productService.deactivate(5L);
        assertFalse(deactivated.active());
        verify(productRepository).save(existing);
    }

    @Test
    void getActiveByIdRejectsInactiveProduct() {
        Supplier supplier = supplier(1L, "Alimentos Valle", true);
        Product inactiveProduct = product(8L, "Descontinuado", "Cat", "1000.00", "1500.00", 5, supplier, false);
        when(productRepository.findWithSupplierById(8L)).thenReturn(Optional.of(inactiveProduct));

        assertThrows(BusinessRuleException.class, () -> productService.getActiveById(8L));
    }

    private static Supplier supplier(Long id, String name, boolean active) {
        Supplier supplier = new Supplier(name, "contacto@example");
        ReflectionTestUtils.setField(supplier, "id", id);
        supplier.setActive(active);
        return supplier;
    }

    private static Product product(
            Long id, String name, String category, String cost, String price,
            int minStock, Supplier supplier, boolean active) {
        Product product = new Product(name, category, new BigDecimal(cost), new BigDecimal(price), minStock, supplier);
        ReflectionTestUtils.setField(product, "id", id);
        product.setActive(active);
        return product;
    }
}
