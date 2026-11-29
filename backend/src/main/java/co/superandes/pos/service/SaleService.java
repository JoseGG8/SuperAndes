package co.superandes.pos.service;

import co.superandes.crm.dto.CustomerResponse;
import co.superandes.crm.service.CustomerService;
import co.superandes.pos.domain.Branch;
import co.superandes.pos.domain.Sale;
import co.superandes.pos.domain.SaleItem;
import co.superandes.pos.dto.BranchResponse;
import co.superandes.pos.dto.SaleItemRequest;
import co.superandes.pos.dto.SaleRequest;
import co.superandes.pos.dto.SaleResponse;
import co.superandes.pos.dto.SaleSummaryResponse;
import co.superandes.pos.repository.SaleRepository;
import co.superandes.scm.dto.ProductResponse;
import co.superandes.scm.service.InventoryService;
import co.superandes.scm.service.ProductService;
import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.exception.ResourceNotFoundException;
import co.superandes.shared.util.CsvExportUtil;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Lógica transaccional y de consulta para ventas en punto de venta (POS).
 */
@Service
public class SaleService {

    private final SaleRepository saleRepository;
    private final BranchService branchService;
    private final CustomerService customerService;
    private final ProductService productService;
    private final InventoryService inventoryService;

    public SaleService(
            SaleRepository saleRepository,
            BranchService branchService,
            CustomerService customerService,
            ProductService productService,
            InventoryService inventoryService) {
        this.saleRepository = saleRepository;
        this.branchService = branchService;
        this.customerService = customerService;
        this.productService = productService;
        this.inventoryService = inventoryService;
    }

    @Transactional
    public SaleResponse create(SaleRequest request, Long userId) {
        Branch branch = branchService.findEntityOrThrow(request.branchId());
        CustomerResponse customer = request.customerId() != null
                ? customerService.getById(request.customerId())
                : null;

        // Ordenar y agrupar por productId evita bloqueos cruzados ante ventas concurrentes
        Map<Long, Integer> quantitiesByProduct = aggregateQuantities(request);

        Sale sale = new Sale(branch, customer != null ? customer.id() : null, userId, Instant.now(), BigDecimal.ZERO);
        Map<Long, String> productNames = new HashMap<>();
        BigDecimal total = BigDecimal.ZERO;

        for (Map.Entry<Long, Integer> entry : quantitiesByProduct.entrySet()) {
            Long productId = entry.getKey();
            int quantity = entry.getValue();

            ProductResponse product = productService.getActiveById(productId);
            inventoryService.decreaseStock(productId, branch.getId(), quantity);

            BigDecimal lineSubtotal = product.price().multiply(BigDecimal.valueOf(quantity));
            total = total.add(lineSubtotal);

            sale.addItem(new SaleItem(productId, quantity, product.price(), product.cost()));
            productNames.put(productId, product.name());
        }

        sale.setTotal(total);
        Sale saved = saleRepository.save(sale);
        return SaleResponse.from(saved, customer != null ? customer.name() : null, productNames);
    }

    @Transactional(readOnly = true)
    public List<SaleSummaryResponse> list(LocalDate from, LocalDate to, Long branchId, Long customerId) {
        List<Sale> sales = findSales(from, to, branchId, customerId);

        Set<Long> customerIds = sales.stream()
                .map(Sale::getCustomerId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> customerNames = customerService.mapNamesByIds(customerIds);

        return sales.stream()
                .map(sale -> SaleSummaryResponse.from(
                        sale,
                        sale.getCustomerId() != null ? customerNames.get(sale.getCustomerId()) : null))
                .toList();
    }

    @Transactional(readOnly = true)
    public SaleResponse getById(Long id) {
        Sale sale = saleRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Venta no encontrada con id: " + id));

        String customerName = sale.getCustomerId() != null
                ? customerService.getById(sale.getCustomerId()).name()
                : null;

        Set<Long> productIds = sale.getItems().stream()
                .map(SaleItem::getProductId)
                .collect(Collectors.toSet());
        Map<Long, String> productNames = productService.mapNamesByIds(productIds);

        return SaleResponse.from(sale, customerName, productNames);
    }

    @Transactional(readOnly = true)
    public List<SaleSummaryResponse> listByCustomer(Long customerId) {
        customerService.getById(customerId);
        return list(null, null, null, customerId);
    }

    @Transactional(readOnly = true)
    public byte[] exportSalesByBranchCsv(LocalDate from, LocalDate to, Long branchId) {
        List<Sale> sales = findSales(from, to, branchId, null);

        List<BranchResponse> branches = branchId != null
                ? List.of(branchService.getById(branchId))
                : branchService.list();

        Map<Long, Long> countByBranch = new HashMap<>();
        Map<Long, BigDecimal> totalByBranch = new HashMap<>();
        for (Sale sale : sales) {
            Long id = sale.getBranch().getId();
            countByBranch.merge(id, 1L, Long::sum);
            totalByBranch.merge(id, sale.getTotal(), BigDecimal::add);
        }

        String fromLabel = from != null ? from.toString() : "INICIO";
        String toLabel = to != null ? to.toString() : "HOY";
        List<String> headers = List.of(
                "sucursal_id", "sucursal", "ciudad", "desde", "hasta", "numero_ventas", "total_ventas_cop"
        );
        List<List<String>> rows = branches.stream()
                .map(branch -> {
                    long count = countByBranch.getOrDefault(branch.id(), 0L);
                    BigDecimal total = totalByBranch.getOrDefault(branch.id(), BigDecimal.ZERO)
                            .setScale(2, RoundingMode.HALF_UP);
                    return List.of(
                            String.valueOf(branch.id()),
                            branch.name(),
                            branch.city(),
                            fromLabel,
                            toLabel,
                            String.valueOf(count),
                            total.toPlainString()
                    );
                })
                .toList();

        return CsvExportUtil.toCsvBytes(headers, rows);
    }

    private List<Sale> findSales(LocalDate from, LocalDate to, Long branchId, Long customerId) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessRuleException("La fecha 'desde' no puede ser posterior a 'hasta'");
        }
        Specification<Sale> spec = buildFilterSpec(from, to, branchId, customerId);
        return saleRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "date", "id"));
    }

    private static Map<Long, Integer> aggregateQuantities(SaleRequest request) {
        Map<Long, Integer> aggregated = new TreeMap<>();
        for (SaleItemRequest item : request.items()) {
            aggregated.merge(item.productId(), item.quantity(), Integer::sum);
        }
        return aggregated;
    }

    private static Specification<Sale> buildFilterSpec(
            LocalDate from, LocalDate to, Long branchId, Long customerId) {
        return (root, query, cb) -> {
            if (Long.class != query.getResultType() && long.class != query.getResultType()) {
                root.fetch("branch", JoinType.INNER);
            }

            List<Predicate> predicates = new ArrayList<>();
            if (from != null) {
                Instant start = from.atStartOfDay(ZoneOffset.UTC).toInstant();
                predicates.add(cb.greaterThanOrEqualTo(root.get("date"), start));
            }
            if (to != null) {
                Instant endExclusive = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
                predicates.add(cb.lessThan(root.get("date"), endExclusive));
            }
            if (branchId != null) {
                predicates.add(cb.equal(root.get("branch").get("id"), branchId));
            }
            if (customerId != null) {
                predicates.add(cb.equal(root.get("customerId"), customerId));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
