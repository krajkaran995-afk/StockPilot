package com.stockpilot.reporting;

import com.stockpilot.catalog.ProductRepository;
import com.stockpilot.contact.SupplierRepository;
import com.stockpilot.contact.CustomerRepository;
import com.stockpilot.orders.OrderService;
import com.stockpilot.orders.PurchaseOrder;
import com.stockpilot.orders.PurchaseOrderRepository;
import com.stockpilot.orders.PurchaseStatus;
import com.stockpilot.orders.SupplierReturnRepository;
import com.stockpilot.orders.SalesOrder;
import com.stockpilot.orders.CustomerReturnRepository;
import com.stockpilot.orders.SalesOrderRepository;
import com.stockpilot.orders.SalesStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private final ProductRepository products;
    private final SupplierRepository suppliers;
    private final PurchaseOrderRepository purchases;
    private final SalesOrderRepository sales;
    private final CustomerRepository customers;
    private final CustomerReturnRepository returns;
    private final SupplierReturnRepository supplierReturns;

    public ReportService(ProductRepository products, SupplierRepository suppliers,
                         PurchaseOrderRepository purchases, SalesOrderRepository sales, CustomerRepository customers,
                         CustomerReturnRepository returns, SupplierReturnRepository supplierReturns) {
        this.products = products; this.suppliers = suppliers; this.purchases = purchases; this.sales = sales;
        this.customers = customers; this.returns = returns; this.supplierReturns = supplierReturns;
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard(int requestedDays) {
        return dashboard(requestedDays, true);
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard(int requestedDays, boolean includePurchases) {
        return dashboard(requestedDays, includePurchases, true);
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard(int requestedDays, boolean includePurchases, boolean includeSales) {
        int days = Math.min(Math.max(requestedDays, 7), 90);
        Instant since = LocalDate.now(ZoneOffset.UTC).minusDays(days - 1L).atStartOfDay().toInstant(ZoneOffset.UTC);
        List<SalesOrder> completed = new ArrayList<>();
        if (includeSales) {
            for (SalesStatus status : List.of(SalesStatus.FULFILLED, SalesStatus.PARTIALLY_FULFILLED, SalesStatus.CANCELLED)) {
                completed.addAll(sales.findByStatusAndCreatedAtAfterOrderByCreatedAtAsc(status, since));
            }
        }
        completed.sort(Comparator.comparing(SalesOrder::getCreatedAt));
        BigDecimal salesTotal = completed.stream().map(this::netRevenue).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<SalesPoint> series = includeSales ? buildSeries(completed, days) : List.of();
        List<PurchaseOrder> received = includePurchases ? new ArrayList<>(purchases.findByStatusAndCreatedAtAfterOrderByCreatedAtAsc(PurchaseStatus.RECEIVED, since)) : new ArrayList<>();
        List<PurchaseOrder> partiallyReceived = includePurchases ? purchases.findByStatusAndCreatedAtAfterOrderByCreatedAtAsc(PurchaseStatus.PARTIALLY_RECEIVED, since) : List.of();
        received.addAll(partiallyReceived);
        received.sort(Comparator.comparing(PurchaseOrder::getCreatedAt));
        BigDecimal purchaseTotal = received.stream().map(this::receivedValue).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pendingPurchaseValue = includePurchases ? purchases.findAllByStatusIn(List.of(PurchaseStatus.PENDING, PurchaseStatus.SUBMITTED, PurchaseStatus.APPROVED, PurchaseStatus.PARTIALLY_RECEIVED)).stream().map(this::pendingValue).reduce(BigDecimal.ZERO, BigDecimal::add) : BigDecimal.ZERO;
        List<TrendPoint> purchaseSeries = buildPurchaseSeries(received, days);
        List<CategoryPoint> categoryDistribution = products.categoryDistribution().stream()
                .map(row -> new CategoryPoint(String.valueOf(row[0]), ((Number) row[1]).longValue())).toList();
        List<StatusPoint> orderStatusDistribution;
        if (includePurchases && includeSales) {
            orderStatusDistribution = List.of(
                    new StatusPoint("Pending purchase", purchases.countByStatus(PurchaseStatus.PENDING) + purchases.countByStatus(PurchaseStatus.SUBMITTED) + purchases.countByStatus(PurchaseStatus.APPROVED) + purchases.countByStatus(PurchaseStatus.PARTIALLY_RECEIVED)),
                    new StatusPoint("Pending sales", sales.countByStatus(SalesStatus.DRAFT) + sales.countByStatus(SalesStatus.PENDING)),
                    new StatusPoint("Active sales", sales.countByStatus(SalesStatus.CONFIRMED) + sales.countByStatus(SalesStatus.PROCESSING) + sales.countByStatus(SalesStatus.PARTIALLY_FULFILLED)),
                    new StatusPoint("Completed", purchases.countByStatus(PurchaseStatus.RECEIVED) + sales.countByStatus(SalesStatus.FULFILLED)),
                    new StatusPoint("Cancelled", purchases.countByStatus(PurchaseStatus.CANCELLED) + sales.countByStatus(SalesStatus.CANCELLED)));
        } else if (includePurchases) {
            orderStatusDistribution = List.of(
                    new StatusPoint("Pending purchase", purchases.countByStatus(PurchaseStatus.PENDING) + purchases.countByStatus(PurchaseStatus.SUBMITTED) + purchases.countByStatus(PurchaseStatus.APPROVED) + purchases.countByStatus(PurchaseStatus.PARTIALLY_RECEIVED)),
                    new StatusPoint("Completed purchases", purchases.countByStatus(PurchaseStatus.RECEIVED)),
                    new StatusPoint("Cancelled purchases", purchases.countByStatus(PurchaseStatus.CANCELLED)));
        } else if (includeSales) {
            orderStatusDistribution = List.of(
                    new StatusPoint("Pending sales", sales.countByStatus(SalesStatus.DRAFT) + sales.countByStatus(SalesStatus.PENDING)),
                    new StatusPoint("Active sales", sales.countByStatus(SalesStatus.CONFIRMED) + sales.countByStatus(SalesStatus.PROCESSING) + sales.countByStatus(SalesStatus.PARTIALLY_FULFILLED)),
                    new StatusPoint("Completed sales", sales.countByStatus(SalesStatus.FULFILLED)),
                    new StatusPoint("Cancelled sales", sales.countByStatus(SalesStatus.CANCELLED)));
        } else {
            orderStatusDistribution = List.of();
        }

        List<OrderService.OrderSummary> recent = new ArrayList<>();
        if (includePurchases) purchases.findTop5ByOrderByCreatedAtDesc().forEach(order -> recent.add(purchaseSummary(order)));
        if (includeSales) sales.findTop5ByOrderByCreatedAtDesc().forEach(order -> recent.add(salesSummary(order)));
        recent.sort(Comparator.comparing(OrderService.OrderSummary::createdAt).reversed());

        long outOfStock = products.countOutOfStock();
        long totalStock = products.totalStockQuantity();
        long activeCustomers = customers.countByActiveTrue();
        long completedOrders = (includePurchases ? purchases.countByStatus(PurchaseStatus.RECEIVED) : 0)
                + (includeSales ? sales.countByStatus(SalesStatus.FULFILLED) : 0);
        return new Dashboard(products.countByActiveTrue(), totalStock, includePurchases ? products.inventoryValue() : BigDecimal.ZERO, outOfStock,
                products.countLowStock(), includePurchases ? suppliers.countByActiveTrue() : 0, activeCustomers,
                includePurchases ? purchases.countByStatus(PurchaseStatus.PENDING) + purchases.countByStatus(PurchaseStatus.SUBMITTED) + purchases.countByStatus(PurchaseStatus.APPROVED) + purchases.countByStatus(PurchaseStatus.PARTIALLY_RECEIVED) : 0,
                includeSales ? sales.countByStatus(SalesStatus.DRAFT) + sales.countByStatus(SalesStatus.PENDING)
                        + sales.countByStatus(SalesStatus.CONFIRMED) + sales.countByStatus(SalesStatus.PROCESSING)
                        + sales.countByStatus(SalesStatus.PARTIALLY_FULFILLED) : 0,
                completedOrders, salesTotal, purchaseTotal, pendingPurchaseValue, series, purchaseSeries, categoryDistribution,
                orderStatusDistribution, recent.stream().limit(8).toList(),
                products.findLowStock().stream().limit(8).map(ProductView::from).toList());
    }

    @Transactional(readOnly = true)
    public List<ReportMetric> summary() {
        return List.of(
                new ReportMetric("Active products", products.countByActiveTrue(), "items"),
                new ReportMetric("Current stock valuation", products.inventoryValue(), "USD"),
                new ReportMetric("Low stock items", products.countLowStock(), "items"),
                new ReportMetric("Out-of-stock items", products.countOutOfStock(), "items"),
                new ReportMetric("Active customers", customers.countByActiveTrue(), "customers"),
                new ReportMetric("Active suppliers", suppliers.countByActiveTrue(), "suppliers"),
                new ReportMetric("Pending purchase orders", purchases.countByStatus(PurchaseStatus.PENDING)
                        + purchases.countByStatus(PurchaseStatus.SUBMITTED) + purchases.countByStatus(PurchaseStatus.APPROVED)
                        + purchases.countByStatus(PurchaseStatus.PARTIALLY_RECEIVED), "orders"),
                new ReportMetric("Fulfilled sales orders", sales.countByStatus(SalesStatus.FULFILLED), "orders"));
    }

    private List<SalesPoint> buildSeries(List<SalesOrder> orders, int days) {
        int intervals = days <= 7 ? 7 : 6;
        int intervalLength = Math.max(1, (int) Math.ceil(days / (double) intervals));
        List<SalesPoint> points = new ArrayList<>();
        LocalDate start = LocalDate.now(ZoneOffset.UTC).minusDays(days - 1L);
        for (int index = 0; index < intervals; index++) {
            LocalDate from = start.plusDays((long) index * intervalLength);
            LocalDate until = from.plusDays(intervalLength);
            BigDecimal amount = orders.stream()
                    .filter(order -> !order.getCreatedAt().isBefore(from.atStartOfDay().toInstant(ZoneOffset.UTC))
                            && order.getCreatedAt().isBefore(until.atStartOfDay().toInstant(ZoneOffset.UTC)))
                    .map(this::netRevenue).reduce(BigDecimal.ZERO, BigDecimal::add);
            points.add(new SalesPoint(from.getMonthValue() + "/" + from.getDayOfMonth(), amount));
        }
        return points;
    }

    private List<TrendPoint> buildPurchaseSeries(List<PurchaseOrder> orders, int days) {
        int intervals = days <= 7 ? 7 : 6;
        int intervalLength = Math.max(1, (int) Math.ceil(days / (double) intervals));
        List<TrendPoint> points = new ArrayList<>();
        LocalDate start = LocalDate.now(ZoneOffset.UTC).minusDays(days - 1L);
        for (int index = 0; index < intervals; index++) {
            LocalDate from = start.plusDays((long) index * intervalLength);
            LocalDate until = from.plusDays(intervalLength);
            BigDecimal amount = orders.stream()
                    .filter(order -> !order.getCreatedAt().isBefore(from.atStartOfDay().toInstant(ZoneOffset.UTC))
                            && order.getCreatedAt().isBefore(until.atStartOfDay().toInstant(ZoneOffset.UTC)))
                    .map(this::receivedValue).reduce(BigDecimal.ZERO, BigDecimal::add);
            points.add(new TrendPoint(from.getMonthValue() + "/" + from.getDayOfMonth(), amount));
        }
        return points;
    }

    private BigDecimal receivedValue(PurchaseOrder order) {
        BigDecimal receivedSubtotal = order.getItems().stream().map(item -> {
            long returned = supplierReturns.sumQuantityByItemId(item.getId());
            int netQuantity = Math.max(0, item.getReceivedQuantity() - Math.toIntExact(returned));
            return item.getUnitCost().multiply(BigDecimal.valueOf(netQuantity));
        }).reduce(BigDecimal.ZERO, BigDecimal::add);
        return allocatedPurchaseValue(order, receivedSubtotal);
    }

    private BigDecimal allocatedPurchaseValue(PurchaseOrder order, BigDecimal receivedSubtotal) {
        if (order.getSubtotal().signum() == 0) return BigDecimal.ZERO.setScale(2);
        BigDecimal ratio = receivedSubtotal.divide(order.getSubtotal(), 8, java.math.RoundingMode.HALF_UP);
        return receivedSubtotal.add(order.getTaxAmount().multiply(ratio)).subtract(order.getDiscountAmount().multiply(ratio)).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private BigDecimal netRevenue(SalesOrder order) {
        if (order.getSubtotal().signum() == 0) return BigDecimal.ZERO.setScale(2);
        BigDecimal multiplier = order.getTotal().divide(order.getSubtotal(), 10, java.math.RoundingMode.HALF_UP);
        BigDecimal netItems = order.getItems().stream().map(item -> {
            long returned = returns.sumQuantityByItemId(item.getId());
            int netQuantity = Math.max(0, item.getFulfilledQuantity() - Math.toIntExact(returned));
            return item.getUnitPrice().multiply(BigDecimal.valueOf(netQuantity));
        }).reduce(BigDecimal.ZERO, BigDecimal::add);
        return netItems.multiply(multiplier).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private BigDecimal pendingValue(PurchaseOrder order) {
        BigDecimal receivedSubtotal = order.getItems().stream()
                .map(item -> item.getUnitCost().multiply(BigDecimal.valueOf(item.getReceivedQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return order.getTotal().subtract(allocatedPurchaseValue(order, receivedSubtotal))
                .max(BigDecimal.ZERO).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private OrderService.OrderSummary purchaseSummary(PurchaseOrder order) {
        return new OrderService.OrderSummary(order.getId(), order.getOrderNumber(), null, order.getSupplier().getName(),
                order.getStatus().name(), order.getTotal(), order.getCreatedAt());
    }

    private OrderService.OrderSummary salesSummary(SalesOrder order) {
        return new OrderService.OrderSummary(order.getId(), order.getOrderNumber(), order.getCustomer().getName(), null,
                order.getStatus().name(), order.getTotal(), order.getCreatedAt());
    }

    public record Dashboard(long activeProducts, long totalStockQuantity, BigDecimal stockValue, long outOfStockCount,
                            long lowStockCount, long suppliers, long activeCustomers, long pendingPurchases,
                            long pendingSales, long completedOrders, BigDecimal salesTotal, BigDecimal purchaseTotal, BigDecimal pendingPurchaseValue,
                            List<SalesPoint> salesSeries, List<TrendPoint> purchaseSeries,
                            List<CategoryPoint> categoryDistribution, List<StatusPoint> orderStatusDistribution,
                            List<OrderService.OrderSummary> recentOrders, List<ProductView> lowStockProducts) {}
    public record SalesPoint(String label, BigDecimal sales) {}
    public record TrendPoint(String label, BigDecimal amount) {}
    public record CategoryPoint(String label, long count) {}
    public record StatusPoint(String label, long count) {}
    public record ReportMetric(String metric, Object value, String unit) {}
    public record ProductView(Long id, String sku, String name, String category, String unit, BigDecimal costPrice,
                              BigDecimal sellingPrice, int reorderThreshold, int quantityOnHand, int quantityReserved,
                              boolean active) {
        static ProductView from(com.stockpilot.catalog.Product product) {
            return new ProductView(product.getId(), product.getSku(), product.getName(), product.getCategory().getName(),
                    product.getUnit(), product.getCostPrice(), product.getSellingPrice(), product.getReorderThreshold(),
                    product.getQuantityOnHand(), product.getQuantityReserved(), product.isActive());
        }
    }
}
