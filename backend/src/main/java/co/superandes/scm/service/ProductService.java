package co.superandes.scm.service;

import co.superandes.scm.domain.Product;
import co.superandes.scm.domain.Supplier;
import co.superandes.scm.dto.ProductRequest;
import co.superandes.scm.dto.ProductResponse;
import co.superandes.scm.repository.ProductRepository;
import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.exception.ResourceNotFoundException;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Lógica de negocio para el catálogo de productos con baja lógica.
 */
@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final SupplierService supplierService;

    public ProductService(ProductRepository productRepository, SupplierService supplierService) {
        this.productRepository = productRepository;
        this.supplierService = supplierService;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> list(String category, Long supplierId, Boolean active) {
        Specification<Product> spec = buildFilterSpec(category, supplierId, active);
        return productRepository.findAll(spec, Sort.by(Sort.Direction.ASC, "id"))
                .stream()
                .map(ProductResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        return ProductResponse.from(findEntityOrThrow(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Supplier supplier = resolveActiveSupplier(request.supplierId());
        Product product = new Product(
                request.name().trim(),
                request.category().trim(),
                request.cost(),
                request.price(),
                request.minStock(),
                supplier
        );
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = findEntityOrThrow(id);
        Supplier supplier = resolveActiveSupplier(request.supplierId());

        product.setName(request.name().trim());
        product.setCategory(request.category().trim());
        product.setCost(request.cost());
        product.setPrice(request.price());
        product.setMinStock(request.minStock());
        product.setSupplier(supplier);

        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public ProductResponse deactivate(Long id) {
        Product product = findEntityOrThrow(id);
        product.setActive(Boolean.FALSE);
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional(readOnly = true)
    public Product findEntityOrThrow(Long id) {
        return productRepository.findWithSupplierById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id: " + id));
    }

    @Transactional(readOnly = true)
    public ProductResponse getActiveById(Long id) {
        Product product = findEntityOrThrow(id);
        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new BusinessRuleException("El producto con id " + id + " se encuentra inactivo");
        }
        return ProductResponse.from(product);
    }

    @Transactional(readOnly = true)
    public Map<Long, String> mapNamesByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return productRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Product::getId, Product::getName));
    }

    private Supplier resolveActiveSupplier(Long supplierId) {
        Supplier supplier = supplierService.findEntityOrThrow(supplierId);
        if (!Boolean.TRUE.equals(supplier.getActive())) {
            throw new BusinessRuleException("No se puede asociar un producto a un proveedor inactivo");
        }
        return supplier;
    }

    private static Specification<Product> buildFilterSpec(String category, Long supplierId, Boolean active) {
        return (root, query, cb) -> {
            if (Long.class != query.getResultType() && long.class != query.getResultType()) {
                root.fetch("supplier", JoinType.INNER);
            }

            List<Predicate> predicates = new ArrayList<>();
            if (category != null && !category.isBlank()) {
                String normalizedCategory = category.trim().toLowerCase(Locale.ROOT);
                predicates.add(cb.equal(cb.lower(root.get("category")), normalizedCategory));
            }
            if (supplierId != null) {
                predicates.add(cb.equal(root.get("supplier").get("id"), supplierId));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
