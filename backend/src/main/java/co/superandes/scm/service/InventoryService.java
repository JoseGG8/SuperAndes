package co.superandes.scm.service;

import co.superandes.pos.dto.BranchResponse;
import co.superandes.pos.service.BranchService;
import co.superandes.scm.domain.Inventory;
import co.superandes.scm.domain.InventoryAdjustment;
import co.superandes.scm.domain.Product;
import co.superandes.scm.dto.InventoryAdjustmentRequest;
import co.superandes.scm.dto.InventoryAdjustmentResponse;
import co.superandes.scm.dto.InventoryResponse;
import co.superandes.scm.repository.InventoryAdjustmentRepository;
import co.superandes.scm.repository.InventoryRepository;
import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.util.CsvExportUtil;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Lógica de negocio para consulta de inventario y ajustes atómicos sin stock negativo.
 */
@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final InventoryAdjustmentRepository adjustmentRepository;
    private final ProductService productService;
    private final BranchService branchService;

    public InventoryService(
            InventoryRepository inventoryRepository,
            InventoryAdjustmentRepository adjustmentRepository,
            ProductService productService,
            BranchService branchService) {
        this.inventoryRepository = inventoryRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.productService = productService;
        this.branchService = branchService;
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> list(Long branchId, Long productId, Boolean belowMinimum) {
        Map<Long, BranchResponse> branches = branchService.mapAllById();
        Specification<Inventory> spec = buildInventorySpec(branchId, productId, belowMinimum);
        return inventoryRepository.findAll(spec, Sort.by(Sort.Direction.ASC, "branchId", "id"))
                .stream()
                .map(inv -> InventoryResponse.from(inv, resolveBranchName(branches, inv.getBranchId())))
                .toList();
    }

    @Transactional
    public InventoryAdjustmentResponse adjust(InventoryAdjustmentRequest request, Long userId) {
        if (request.delta() == 0) {
            throw new BusinessRuleException("El ajuste (delta) debe ser distinto de cero");
        }

        Product product = productService.findEntityOrThrow(request.productId());
        BranchResponse branch = branchService.getById(request.branchId());

        applyStockDelta(product, branch.id(), request.delta());

        InventoryAdjustment adjustment = new InventoryAdjustment(
                product,
                branch.id(),
                request.delta(),
                request.reason().trim(),
                userId,
                Instant.now()
        );
        InventoryAdjustment saved = adjustmentRepository.save(adjustment);
        return InventoryAdjustmentResponse.from(saved, branch.name());
    }

    @Transactional(readOnly = true)
    public List<InventoryAdjustmentResponse> listAdjustments(Long branchId, Long productId) {
        Map<Long, BranchResponse> branches = branchService.mapAllById();
        Specification<InventoryAdjustment> spec = buildAdjustmentSpec(branchId, productId);
        return adjustmentRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "date", "id"))
                .stream()
                .map(adj -> InventoryAdjustmentResponse.from(adj, resolveBranchName(branches, adj.getBranchId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> listCritical(Long branchId) {
        Map<Long, BranchResponse> branches = branchService.mapAllById();
        return findCriticalInventories(branchId).stream()
                .map(inv -> InventoryResponse.from(inv, resolveBranchName(branches, inv.getBranchId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] exportCriticalInventoryCsv(Long branchId) {
        Map<Long, BranchResponse> branches = branchService.mapAllById();
        List<Inventory> criticalItems = findCriticalInventories(branchId);

        List<String> headers = List.of(
                "producto_id", "producto", "categoria", "sucursal",
                "cantidad_actual", "stock_minimo", "faltante", "estado"
        );
        List<List<String>> rows = criticalItems.stream()
                .map(inv -> {
                    int qty = inv.getQuantity();
                    int minStock = inv.getProduct().getMinStock();
                    int shortage = Math.max(0, minStock - qty);
                    String status = qty == 0 ? "AGOTADO" : "BAJO_MINIMO";
                    return List.of(
                            String.valueOf(inv.getProduct().getId()),
                            inv.getProduct().getName(),
                            inv.getProduct().getCategory(),
                            resolveBranchName(branches, inv.getBranchId()),
                            String.valueOf(qty),
                            String.valueOf(minStock),
                            String.valueOf(shortage),
                            status
                    );
                })
                .toList();

        return CsvExportUtil.toCsvBytes(headers, rows);
    }

    @Transactional
    public void decreaseStock(Long productId, Long branchId, int quantity) {
        if (quantity <= 0) {
            throw new BusinessRuleException("La cantidad a descontar debe ser mayor a cero");
        }
        int updated = inventoryRepository.adjustStockAtomically(productId, branchId, -quantity);
        if (updated == 0) {
            throw new BusinessRuleException(
                    "Stock insuficiente para el producto " + productId + " en la sucursal " + branchId);
        }
    }

    @Transactional
    public void increaseStock(Long productId, Long branchId, int quantity) {
        if (quantity <= 0) {
            throw new BusinessRuleException("La cantidad a incrementar debe ser mayor a cero");
        }
        Product product = productService.findEntityOrThrow(productId);
        applyStockDelta(product, branchId, quantity);
    }

    private List<Inventory> findCriticalInventories(Long branchId) {
        if (branchId != null) {
            branchService.getById(branchId);
        }
        Specification<Inventory> spec = buildCriticalInventorySpec(branchId);
        return inventoryRepository.findAll(
                spec, Sort.by(Sort.Direction.ASC, "branchId", "quantity", "id"));
    }

    private void applyStockDelta(Product product, Long branchId, int delta) {
        int updated = inventoryRepository.adjustStockAtomically(product.getId(), branchId, delta);
        if (updated > 0) {
            return;
        }
        if (delta < 0) {
            throw new BusinessRuleException(
                    "Stock insuficiente para el producto '" + product.getName() + "' en la sucursal " + branchId);
        }
        inventoryRepository.save(new Inventory(product, branchId, delta));
    }

    private static String resolveBranchName(Map<Long, BranchResponse> branches, Long branchId) {
        BranchResponse branch = branches.get(branchId);
        return branch != null ? branch.name() : "Sucursal #" + branchId;
    }

    private static Specification<Inventory> buildInventorySpec(Long branchId, Long productId, Boolean belowMinimum) {
        return (root, query, cb) -> {
            if (Long.class != query.getResultType() && long.class != query.getResultType()) {
                root.fetch("product", JoinType.INNER);
            }
            List<Predicate> predicates = new ArrayList<>();
            addProductAndBranchPredicates(predicates, root, cb, branchId, productId);
            if (belowMinimum != null) {
                if (belowMinimum) {
                    predicates.add(cb.lessThan(root.get("quantity"), root.get("product").get("minStock")));
                } else {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("quantity"), root.get("product").get("minStock")));
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Specification<Inventory> buildCriticalInventorySpec(Long branchId) {
        return (root, query, cb) -> {
            if (Long.class != query.getResultType() && long.class != query.getResultType()) {
                root.fetch("product", JoinType.INNER);
            }
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("product").get("active")));
            predicates.add(cb.or(
                    cb.equal(root.get("quantity"), 0),
                    cb.lessThan(root.get("quantity"), root.get("product").get("minStock"))
            ));
            if (branchId != null) {
                predicates.add(cb.equal(root.get("branchId"), branchId));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Specification<InventoryAdjustment> buildAdjustmentSpec(Long branchId, Long productId) {
        return (root, query, cb) -> {
            if (Long.class != query.getResultType() && long.class != query.getResultType()) {
                root.fetch("product", JoinType.INNER);
            }
            List<Predicate> predicates = new ArrayList<>();
            addProductAndBranchPredicates(predicates, root, cb, branchId, productId);
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static void addProductAndBranchPredicates(
            List<Predicate> predicates, Root<?> root, CriteriaBuilder cb, Long branchId, Long productId) {
        if (branchId != null) {
            predicates.add(cb.equal(root.get("branchId"), branchId));
        }
        if (productId != null) {
            predicates.add(cb.equal(root.get("product").get("id"), productId));
        }
    }
}
