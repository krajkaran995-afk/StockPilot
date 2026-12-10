package com.stockpilot.contact;

import com.stockpilot.orders.SalesOrderRepository;
import com.stockpilot.orders.CustomerReturnRepository;
import com.stockpilot.orders.SalesOrder;
import com.stockpilot.orders.SalesOrderItem;
import com.stockpilot.orders.SalesStatus;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api/v1/customers/{customerId}")
@PreAuthorize("@rbac.canViewCustomers(authentication)")
public class CustomerInsightsController {
    private static final List<SalesStatus> PENDING = List.of(SalesStatus.DRAFT, SalesStatus.PENDING,
            SalesStatus.CONFIRMED, SalesStatus.PROCESSING, SalesStatus.PARTIALLY_FULFILLED);
    private static final List<SalesStatus> REVENUE = List.of(SalesStatus.FULFILLED, SalesStatus.PARTIALLY_FULFILLED);
    private final CustomerRepository customers;
    private final SalesOrderRepository sales;
    private final CustomerReturnRepository returns;

    public CustomerInsightsController(CustomerRepository customers, SalesOrderRepository sales,
                                      CustomerReturnRepository returns) {
        this.customers = customers;
        this.sales = sales;
        this.returns = returns;
    }

    @GetMapping("/orders")
    @Transactional(readOnly = true)
    public Page<CustomerOrder> orders(@PathVariable Long customerId, Pageable pageable) {
        requireCustomer(customerId);
        return sales.findByCustomer_IdOrderByCreatedAtDesc(customerId, pageable).map(order ->
                new CustomerOrder(order.getId(), order.getOrderNumber(), order.getStatus().name(),
                        order.getTotal(), order.getCreatedAt()));
    }

    @GetMapping("/performance")
    @Transactional(readOnly = true)
    public CustomerPerformance performance(@PathVariable Long customerId) {
        requireCustomer(customerId);
        return new CustomerPerformance(sales.countByCustomer_Id(customerId),
                sales.countByCustomer_IdAndStatusIn(customerId, PENDING),
                sales.countByCustomer_IdAndStatusIn(customerId, REVENUE),
                netSales(customerId));
    }

    private BigDecimal netSales(Long customerId) {
        BigDecimal total = BigDecimal.ZERO;
        List<SalesOrder> orders = sales.findAllByCustomer_IdAndStatusIn(customerId, REVENUE);
        List<SalesOrderItem> items = orders.stream().flatMap(order -> order.getItems().stream()).toList();
        if (items.isEmpty()) return total;
        java.util.Map<Long, Long> returnedByItem = returns.sumQuantitiesByItemIds(
                        items.stream().map(SalesOrderItem::getId).toList()).stream()
                .collect(java.util.stream.Collectors.toMap(row -> (Long) row[0],
                        row -> ((Number) row[1]).longValue()));
        for (SalesOrder order : orders) {
            if (order.getSubtotal().signum() == 0) continue;
            BigDecimal factor = order.getTotal().divide(order.getSubtotal(), 10, java.math.RoundingMode.HALF_UP);
            for (SalesOrderItem item : order.getItems()) {
                long returned = returnedByItem.getOrDefault(item.getId(), 0L);
                long quantity = Math.max(0L, item.getFulfilledQuantity() - returned);
                total = total.add(item.getUnitPrice().multiply(BigDecimal.valueOf(quantity)).multiply(factor));
            }
        }
        return total.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private void requireCustomer(Long id) {
        if (!customers.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found.");
    }

    public record CustomerOrder(Long id, String orderNumber, String status, BigDecimal total,
                                java.time.Instant createdAt) {}
    public record CustomerPerformance(long orderCount, long openOrders, long revenueOrders, BigDecimal salesTotal) {}
}
