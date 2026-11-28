package co.superandes.pos.service;

import co.superandes.crm.dto.CustomerResponse;
import co.superandes.crm.service.CustomerService;
import co.superandes.pos.domain.Branch;
import co.superandes.pos.domain.Sale;
import co.superandes.pos.domain.SaleItem;
import co.superandes.pos.dto.SaleItemRequest;
import co.superandes.pos.dto.SaleRequest;
import co.superandes.pos.dto.SaleResponse;
import co.superandes.pos.repository.SaleRepository;
import co.superandes.scm.dto.ProductResponse;
import co.superandes.scm.service.InventoryService;
import co.superandes.scm.service.ProductService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lógica transaccional para el registro de ventas en punto de venta (POS).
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

    private static Map<Long, Integer> aggregateQuantities(SaleRequest request) {
        Map<Long, Integer> aggregated = new TreeMap<>();
        for (SaleItemRequest item : request.items()) {
            aggregated.merge(item.productId(), item.quantity(), Integer::sum);
        }
        return aggregated;
    }
}
