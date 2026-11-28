package co.superandes.scm.service;

import co.superandes.scm.domain.Supplier;
import co.superandes.scm.dto.SupplierRequest;
import co.superandes.scm.dto.SupplierResponse;
import co.superandes.scm.repository.SupplierRepository;
import co.superandes.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Lógica de negocio para gestión de proveedores con baja lógica.
 */
@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;

    public SupplierService(SupplierRepository supplierRepository) {
        this.supplierRepository = supplierRepository;
    }

    @Transactional(readOnly = true)
    public List<SupplierResponse> list(Boolean active) {
        List<Supplier> suppliers = active == null
                ? supplierRepository.findAllByOrderByIdAsc()
                : supplierRepository.findByActiveOrderByIdAsc(active);
        return suppliers.stream().map(SupplierResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public SupplierResponse getById(Long id) {
        return SupplierResponse.from(findEntityOrThrow(id));
    }

    @Transactional
    public SupplierResponse create(SupplierRequest request) {
        Supplier supplier = new Supplier(request.name().trim(), request.contact().trim());
        Supplier saved = supplierRepository.save(supplier);
        return SupplierResponse.from(saved);
    }

    @Transactional
    public SupplierResponse update(Long id, SupplierRequest request) {
        Supplier supplier = findEntityOrThrow(id);
        supplier.setName(request.name().trim());
        supplier.setContact(request.contact().trim());
        return SupplierResponse.from(supplierRepository.save(supplier));
    }

    @Transactional
    public SupplierResponse deactivate(Long id) {
        Supplier supplier = findEntityOrThrow(id);
        supplier.setActive(Boolean.FALSE);
        return SupplierResponse.from(supplierRepository.save(supplier));
    }

    @Transactional(readOnly = true)
    public Supplier findEntityOrThrow(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Proveedor no encontrado con id: " + id));
    }
}
