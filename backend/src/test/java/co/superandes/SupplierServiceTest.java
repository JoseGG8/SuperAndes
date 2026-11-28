package co.superandes;

import co.superandes.scm.domain.Supplier;
import co.superandes.scm.dto.SupplierRequest;
import co.superandes.scm.dto.SupplierResponse;
import co.superandes.scm.repository.SupplierRepository;
import co.superandes.scm.service.SupplierService;
import co.superandes.shared.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupplierServiceTest {

    @Mock
    private SupplierRepository supplierRepository;

    private SupplierService supplierService;

    @BeforeEach
    void setUp() {
        supplierService = new SupplierService(supplierRepository);
    }

    @Test
    void listWithoutFilterQueriesAllAndWithFilterQueriesActive() {
        Supplier activeSupplier = supplierWithId(1L, "Proveedor Uno", "uno@example", true);
        Supplier inactiveSupplier = supplierWithId(2L, "Proveedor Dos", "dos@example", false);

        when(supplierRepository.findAllByOrderByIdAsc()).thenReturn(List.of(activeSupplier, inactiveSupplier));
        when(supplierRepository.findByActiveOrderByIdAsc(true)).thenReturn(List.of(activeSupplier));

        assertEquals(2, supplierService.list(null).size());
        List<SupplierResponse> onlyActive = supplierService.list(true);
        assertEquals(1, onlyActive.size());
        assertEquals("Proveedor Uno", onlyActive.getFirst().name());
    }

    @Test
    void createTrimsFieldsAndDefaultsActiveTrue() {
        when(supplierRepository.save(any(Supplier.class))).thenAnswer(invocation -> {
            Supplier s = invocation.getArgument(0);
            ReflectionTestUtils.setField(s, "id", 10L);
            return s;
        });

        SupplierResponse response = supplierService.create(
                new SupplierRequest("  Distribuidora Sur  ", "  contacto@sur.example  "));

        assertEquals(10L, response.id());
        assertEquals("Distribuidora Sur", response.name());
        assertEquals("contacto@sur.example", response.contact());
        assertTrue(response.active());
    }

    @Test
    void updateModifiesFieldsAndThrowsWhenNotFound() {
        Supplier existing = supplierWithId(3L, "Viejo Nombre", "viejo@example", true);
        when(supplierRepository.findById(3L)).thenReturn(Optional.of(existing));
        when(supplierRepository.save(any(Supplier.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SupplierResponse updated = supplierService.update(3L, new SupplierRequest("  Nuevo Nombre ", " nuevo@example "));
        assertEquals("Nuevo Nombre", updated.name());
        assertEquals("nuevo@example", updated.contact());

        when(supplierRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> supplierService.update(99L, new SupplierRequest("X", "Y")));
    }

    @Test
    void deactivatePerformsLogicalDelete() {
        Supplier existing = supplierWithId(4L, "Proveedor Activo", "activo@example", true);
        when(supplierRepository.findById(4L)).thenReturn(Optional.of(existing));
        when(supplierRepository.save(any(Supplier.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SupplierResponse deactivated = supplierService.deactivate(4L);

        assertFalse(deactivated.active());
        verify(supplierRepository).save(existing);
    }

    @Test
    void getByIdThrowsWhenMissing() {
        when(supplierRepository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> supplierService.getById(404L));
    }

    private static Supplier supplierWithId(Long id, String name, String contact, boolean active) {
        Supplier supplier = new Supplier(name, contact);
        ReflectionTestUtils.setField(supplier, "id", id);
        supplier.setActive(active);
        return supplier;
    }
}
