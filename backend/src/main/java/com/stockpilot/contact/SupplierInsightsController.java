package com.stockpilot.contact;

import com.stockpilot.catalog.ProductRepository;
import com.stockpilot.orders.PurchaseOrderRepository;
import com.stockpilot.orders.PurchaseStatus;
import com.stockpilot.orders.SupplierReturnRepository;
import com.stockpilot.security.RbacService;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/suppliers/{supplierId}")
public class SupplierInsightsController {
    private final ProductRepository products;
    private final PurchaseOrderRepository purchases;
    private final SupplierRepository suppliers;
    private final SupplierReturnRepository returns;
    public SupplierInsightsController(ProductRepository products, PurchaseOrderRepository purchases,
                                      SupplierRepository suppliers, SupplierReturnRepository returns) {
        this.products = products; this.purchases = purchases; this.suppliers = suppliers; this.returns = returns;
    }

    @GetMapping("/products")
    @PreAuthorize("@rbac.canViewSuppliers(authentication)")
    Page<SupplierProduct> products(@PathVariable Long supplierId, Pageable pageable) {
        requireSupplier(supplierId);
        return products.findBySupplier_Id(supplierId, pageable).map(p -> new SupplierProduct(p.getId(), p.getSku(), p.getName(), p.isActive(), p.getQuantityOnHand()));
    }

    @GetMapping("/purchase-orders")
    @PreAuthorize("@rbac.canManagePurchaseOrders(authentication)")
    Page<SupplierPurchase> purchaseHistory(@PathVariable Long supplierId, Pageable pageable) {
        requireSupplier(supplierId);
        return purchases.findBySupplier_Id(supplierId, pageable).map(p -> new SupplierPurchase(p.getId(), p.getOrderNumber(), p.getStatus().name(), p.getTotal(), p.getCreatedAt(), p.getExpectedDeliveryDate()));
    }

    @GetMapping("/performance")
    @PreAuthorize("@rbac.canManagePurchaseOrders(authentication)")
    SupplierPerformance performance(@PathVariable Long supplierId) {
        requireSupplier(supplierId);
        List<com.stockpilot.orders.PurchaseOrder> orders = purchases.findBySupplier_Id(supplierId);
        BigDecimal spend = orders.stream().map(this::receivedValue).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new SupplierPerformance(orders.size(), orders.stream().filter(p -> p.getStatus() == PurchaseStatus.RECEIVED).count(),
                orders.stream().filter(p -> p.getStatus() == PurchaseStatus.PENDING || p.getStatus() == PurchaseStatus.SUBMITTED || p.getStatus() == PurchaseStatus.APPROVED || p.getStatus() == PurchaseStatus.PARTIALLY_RECEIVED).count(), spend);
    }

    private BigDecimal receivedValue(com.stockpilot.orders.PurchaseOrder order) {
        BigDecimal receivedSubtotal = order.getItems().stream().map(item -> {
            long returned = returns.sumQuantityByItemId(item.getId());
            int netQuantity = Math.max(0, item.getReceivedQuantity() - Math.toIntExact(returned));
            return item.getUnitCost().multiply(BigDecimal.valueOf(netQuantity));
        }).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (order.getSubtotal().signum() == 0) return BigDecimal.ZERO.setScale(2);
        BigDecimal ratio = receivedSubtotal.divide(order.getSubtotal(), 8, java.math.RoundingMode.HALF_UP);
        return receivedSubtotal.add(order.getTaxAmount().multiply(ratio)).subtract(order.getDiscountAmount().multiply(ratio)).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private void requireSupplier(Long id) { if (!suppliers.existsById(id)) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Supplier not found."); }
    public record SupplierProduct(Long id, String sku, String name, boolean active, int quantityOnHand) {}
    public record SupplierPurchase(Long id, String orderNumber, String status, BigDecimal total, java.time.Instant createdAt, java.time.LocalDate expectedDeliveryDate) {}
    public record SupplierPerformance(long orderCount, long completedOrders, long openOrders, BigDecimal receivedPurchaseValue) {}
}
