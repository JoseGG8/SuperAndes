package co.superandes;

import co.superandes.crm.domain.Customer;
import co.superandes.crm.dto.CustomerRequest;
import co.superandes.crm.dto.CustomerResponse;
import co.superandes.crm.repository.CustomerRepository;
import co.superandes.crm.service.CustomerService;
import co.superandes.shared.exception.ConflictException;
import co.superandes.shared.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    private CustomerService customerService;

    @BeforeEach
    void setUp() {
        customerService = new CustomerService(customerRepository);
    }

    @Test
    void listWithoutFilterAndWithDocumentFilter() {
        Customer c1 = customer(1L, "Camila Restrepo", "CC-10000001", "camila@clientes.example");
        Customer c2 = customer(2L, "Mateo Vargas", "CC-10000002", "mateo@clientes.example");

        when(customerRepository.findAllByOrderByIdAsc()).thenReturn(List.of(c1, c2));
        when(customerRepository.findByDocumentContainingIgnoreCaseOrderByIdAsc("10000001")).thenReturn(List.of(c1));

        assertEquals(2, customerService.list(null).size());
        List<CustomerResponse> filtered = customerService.list(" 10000001 ");
        assertEquals(1, filtered.size());
        assertEquals("CC-10000001", filtered.getFirst().document());
    }

    @Test
    void createNormalizesAndSavesCustomer() {
        when(customerRepository.existsByDocumentIgnoreCase("CC-10000031")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> {
            Customer saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 31L);
            return saved;
        });

        CustomerResponse created = customerService.create(new CustomerRequest(
                "  Laura Pineda  ",
                "  CC-10000031  ",
                "  LAURA@Clientes.Example  "
        ));

        assertEquals(31L, created.id());
        assertEquals("Laura Pineda", created.name());
        assertEquals("CC-10000031", created.document());
        assertEquals("laura@clientes.example", created.email());
        assertNotNull(created.registeredAt());
    }

    @Test
    void createRejectsDuplicateDocumentWithConflictException() {
        when(customerRepository.existsByDocumentIgnoreCase("CC-10000001")).thenReturn(true);

        assertThrows(ConflictException.class, () -> customerService.create(
                new CustomerRequest("Otra Persona", " CC-10000001 ", "otra@clientes.example")
        ));

        verify(customerRepository, never()).save(any());
    }

    @Test
    void getByIdReturnsCustomerOrThrows404() {
        Customer c1 = customer(1L, "Camila Restrepo", "CC-10000001", "camila@clientes.example");
        when(customerRepository.findById(1L)).thenReturn(Optional.of(c1));
        when(customerRepository.findById(999L)).thenReturn(Optional.empty());

        assertEquals("Camila Restrepo", customerService.getById(1L).name());
        assertThrows(ResourceNotFoundException.class, () -> customerService.getById(999L));
    }

    private static Customer customer(Long id, String name, String document, String email) {
        Customer customer = new Customer(name, document, email, Instant.now());
        ReflectionTestUtils.setField(customer, "id", id);
        return customer;
    }
}
