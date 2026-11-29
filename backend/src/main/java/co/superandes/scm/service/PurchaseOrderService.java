package co.superandes.scm.service;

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
import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.exception.ResourceNotFoundException;
import jakarta.persistence.criteria.Fetch;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lógica de negocio y máquina de estados para pedidos de compra ({@code PENDIENTE → APROBADO → RECIBIDO / CANCELADO}).
 */
@Service
public class PurchaseOrderService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierService supplierService;
    private final ProductService productService;
    private final InventoryService inventoryService;
    private final BranchService branchService;

    public PurchaseOrderService(
            PurchaseOrderRepository purchaseOrderRepository,
            SupplierService supplierService,
            ProductService productService,
            InventoryService inventoryService,
            BranchService branchService) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierService = supplierService;
        this.productService = productService;
        this.inventoryService = inventoryService;
        this.branchService = branchService;
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrderResponse> list(PurchaseOrderStatus status, Long branchId, Long supplierId) {
        Map<Long, BranchResponse> branches = branchService.mapAllById();
        Specification<PurchaseOrder> spec = buildFilterSpec(status, branchId, supplierId);
        return purchaseOrderRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt", "id"))
                .stream()
                .map(order -> PurchaseOrderResponse.from(order, resolveBranchName(branches, order.getBranchId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PurchaseOrderResponse getById(Long id) {
        PurchaseOrder order = purchaseOrderRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido de compra no encontrado con id: " + id));
        String branchName = branchService.getById(order.getBranchId()).name();
        return PurchaseOrderResponse.from(order, branchName);
    }

    @Transactional
    public PurchaseOrderResponse create(PurchaseOrderRequest request, Long userId) {
        if (request.promisedDate().isBefore(LocalDate.now())) {
            throw new BusinessRuleException("La fecha prometida no puede ser anterior a hoy");
        }

        Supplier supplier = supplierService.findEntityOrThrow(request.supplierId());
        if (!Boolean.TRUE.equals(supplier.getActive())) {
            throw new BusinessRuleException("No se puede crear un pedido para un proveedor inactivo");
        }

        BranchResponse branch = branchService.getById(request.branchId());
        Map<Long, Integer> quantitiesByProduct = aggregateQuantities(request);

        PurchaseOrder order = new PurchaseOrder(supplier, branch.id(), userId, request.promisedDate());

        for (Map.Entry<Long, Integer> entry : quantitiesByProduct.entrySet()) {
            Product product = productService.findEntityOrThrow(entry.getKey());
            if (!Boolean.TRUE.equals(product.getActive())) {
                throw new BusinessRuleException("El producto '" + product.getName() + "' está inactivo");
            }
            if (!product.getSupplier().getId().equals(supplier.getId())) {
                throw new BusinessRuleException(
                        "El producto '" + product.getName() + "' no pertenece al proveedor seleccionado");
            }
            order.addItem(new PurchaseOrderItem(product, entry.getValue()));
        }

        PurchaseOrder saved = purchaseOrderRepository.save(order);
        return PurchaseOrderResponse.from(saved, branch.name());
    }

    @Transactional
    public PurchaseOrderResponse approve(Long id) {
        PurchaseOrder order = findForUpdateOrThrow(id);
        if (order.getStatus() != PurchaseOrderStatus.PENDIENTE) {
            throw new BusinessRuleException(
                    "Solo se pueden aprobar pedidos en estado PENDIENTE (actual: " + order.getStatus() + ")");
        }
        order.setStatus(PurchaseOrderStatus.APROBADO);
        PurchaseOrder saved = purchaseOrderRepository.save(order);
        return toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse receive(Long id) {
        PurchaseOrder order = findForUpdateOrThrow(id);
        if (order.getStatus() != PurchaseOrderStatus.APROBADO) {
            throw new BusinessRuleException(
                    "Solo se pueden recibir pedidos en estado APROBADO (actual: " + order.getStatus() + ")");
        }
        order.setStatus(PurchaseOrderStatus.RECIBIDO);
        order.setDeliveredDate(LocalDate.now());

        for (PurchaseOrderItem item : order.getItems()) {
            inventoryService.increaseStock(item.getProduct().getId(), order.getBranchId(), item.getQuantity());
        }

        PurchaseOrder saved = purchaseOrderRepository.save(order);
        return toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse cancel(Long id) {
        PurchaseOrder order = findForUpdateOrThrow(id);
        if (order.getStatus() != PurchaseOrderStatus.PENDIENTE
                && order.getStatus() != PurchaseOrderStatus.APROBADO) {
            throw new BusinessRuleException(
                    "No se puede cancelar un pedido en estado " + order.getStatus());
        }
        order.setStatus(PurchaseOrderStatus.CANCELADO);
        PurchaseOrder saved = purchaseOrderRepository.save(order);
        return toResponse(saved);
    }

    private PurchaseOrder findForUpdateOrThrow(Long id) {
        return purchaseOrderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido de compra no encontrado con id: " + id));
    }

    private PurchaseOrderResponse toResponse(PurchaseOrder order) {
        String branchName = branchService.getById(order.getBranchId()).name();
        return PurchaseOrderResponse.from(order, branchName);
    }

    private static Map<Long, Integer> aggregateQuantities(PurchaseOrderRequest request) {
        Map<Long, Integer> aggregated = new TreeMap<>();
        for (PurchaseOrderItemRequest item : request.items()) {
            aggregated.merge(item.productId(), item.quantity(), Integer::sum);
        }
        return aggregated;
    }

    private static String resolveBranchName(Map<Long, BranchResponse> branches, Long branchId) {
        BranchResponse branch = branches.get(branchId);
        return branch != null ? branch.name() : "Sucursal #" + branchId;
    }

    private static Specification<PurchaseOrder> buildFilterSpec(
            PurchaseOrderStatus status, Long branchId, Long supplierId) {
        return (root, query, cb) -> {
            if (Long.class != query.getResultType() && long.class != query.getResultType()) {
                root.fetch("supplier", JoinType.INNER);
                Fetch<PurchaseOrder, PurchaseOrderItem> itemsFetch = root.fetch("items", JoinType.LEFT);
                itemsFetch.fetch("product", JoinType.INNER);
            }

            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (branchId != null) {
                predicates.add(cb.equal(root.get("branchId"), branchId));
            }
            if (supplierId != null) {
                predicates.add(cb.equal(root.get("supplier").get("id"), supplierId));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
