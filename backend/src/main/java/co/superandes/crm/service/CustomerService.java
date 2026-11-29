package co.superandes.crm.service;

import co.superandes.crm.domain.Customer;
import co.superandes.crm.dto.CustomerRequest;
import co.superandes.crm.dto.CustomerResponse;
import co.superandes.crm.repository.CustomerRepository;
import co.superandes.shared.exception.ConflictException;
import co.superandes.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Lógica de negocio para creación y consulta de clientes en el CRM básico.
 */
@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> list(String document) {
        List<Customer> customers = (document == null || document.isBlank())
                ? customerRepository.findAllByOrderByIdAsc()
                : customerRepository.findByDocumentContainingIgnoreCaseOrderByIdAsc(document.trim());
        return customers.stream().map(CustomerResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CustomerResponse getById(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado con id: " + id));
        return CustomerResponse.from(customer);
    }

    @Transactional(readOnly = true)
    public Map<Long, String> mapNamesByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return customerRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Customer::getId, Customer::getName));
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        String normalizedDocument = request.document().trim();
        if (customerRepository.existsByDocumentIgnoreCase(normalizedDocument)) {
            throw new ConflictException("Ya existe un cliente registrado con el documento: " + normalizedDocument);
        }

        Customer customer = new Customer(
                request.name().trim(),
                normalizedDocument,
                request.email().trim().toLowerCase(Locale.ROOT),
                Instant.now()
        );
        return CustomerResponse.from(customerRepository.save(customer));
    }
}
