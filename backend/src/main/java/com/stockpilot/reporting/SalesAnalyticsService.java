package com.stockpilot.reporting;

import com.stockpilot.orders.CustomerReturnRepository;
import com.stockpilot.orders.CustomerReturn;
import com.stockpilot.orders.SalesOrder;
import com.stockpilot.orders.SalesOrderItem;
import com.stockpilot.orders.SalesOrderRepository;
import com.stockpilot.orders.SalesStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalesAnalyticsService {
    private static final List<SalesStatus> REVENUE_STATUSES =
            List.of(SalesStatus.PARTIALLY_FULFILLED, SalesStatus.FULFILLED, SalesStatus.CANCELLED);
    private final SalesOrderRepository orders;
    private final CustomerReturnRepository returns;

    public SalesAnalyticsService(SalesOrderRepository orders, CustomerReturnRepository returns) {
        this.orders = orders;
        this.returns = returns;
    }

    @Transactional(readOnly = true)
    public SalesAnalytics analytics(int requestedDays) {
        return analytics(requestedDays, "DAY");
    }

    @Transactional(readOnly = true)
    public SalesAnalytics analytics(int requestedDays, String requestedPeriod) {
        int days = Math.min(Math.max(requestedDays, 7), 365);
        String period = requestedPeriod == null ? "DAY" : requestedPeriod.trim().toUpperCase(java.util.Locale.ROOT);
        if (!Set.of("DAY", "WEEK", "MONTH").contains(period)) {
            throw new IllegalArgumentException("Sales analytics period must be DAY, WEEK, or MONTH.");
        }
        Instant since = LocalDate.now(ZoneOffset.UTC).minusDays(days - 1L)
                .atStartOfDay().toInstant(ZoneOffset.UTC);
        List<SalesOrder> completedOrders = orders.findAllByStatusIn(REVENUE_STATUSES);
        Map<Long, Long> returnedByItem = new HashMap<>();
        for (CustomerReturn returned : returns.findAll()) {
            returnedByItem.merge(returned.getItem().getId(), (long) returned.getQuantity(), Long::sum);
        }

        BigDecimal revenue = BigDecimal.ZERO;
        Map<String, ProductMetric> productMetrics = new HashMap<>();
        Map<String, BigDecimal> customerTotals = new HashMap<>();
        Map<String, BigDecimal> categoryTotals = new HashMap<>();
        Map<String, BigDecimal> trendTotals = new LinkedHashMap<>();
        LocalDate start = LocalDate.now(ZoneOffset.UTC).minusDays(days - 1L);
        for (int day = 0; day < days; day++) {
            trendTotals.put(bucket(start.plusDays(day), start, period), BigDecimal.ZERO);
        }

        for (SalesOrder order : completedOrders) {
            BigDecimal subtotal = order.getSubtotal();
            if (subtotal.signum() == 0) continue;
            BigDecimal netFactor = order.getTotal().divide(subtotal, 10, RoundingMode.HALF_UP);
            BigDecimal orderRevenue = BigDecimal.ZERO;
            for (SalesOrderItem item : order.getItems()) {
                int returnedQuantity = Math.toIntExact(returnedByItem.getOrDefault(item.getId(), 0L));
                int netQuantity = Math.max(0, item.getFulfilledQuantity() - returnedQuantity);
                BigDecimal lineRevenue = item.getUnitPrice().multiply(BigDecimal.valueOf(netQuantity))
                        .multiply(netFactor).setScale(2, RoundingMode.HALF_UP);
                orderRevenue = orderRevenue.add(lineRevenue);
                String key = item.getProduct().getId().toString();
                ProductMetric metric = productMetrics.computeIfAbsent(key, ignored -> new ProductMetric(
                        item.getProduct().getId(), item.getProduct().getName(), item.getProduct().getCategory().getName()));
                metric.quantity += netQuantity;
                metric.revenue = metric.revenue.add(lineRevenue);
            }
            revenue = revenue.add(orderRevenue);
            customerTotals.merge(order.getCustomer().getName(), orderRevenue, BigDecimal::add);
            if (!order.getCreatedAt().isBefore(since)) {
                LocalDate date = order.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate();
                String key = bucket(date, start, period);
                if (trendTotals.containsKey(key)) trendTotals.merge(key, orderRevenue, BigDecimal::add);
            }
        }

        for (ProductMetric metric : productMetrics.values()) {
            categoryTotals.merge(metric.category, metric.revenue, BigDecimal::add);
        }
        List<TrendPoint> trends = trendTotals.entrySet().stream()
                .map(entry -> new TrendPoint(entry.getKey(), entry.getValue().setScale(2, RoundingMode.HALF_UP)))
                .toList();
        return new SalesAnalytics(revenue.setScale(2, RoundingMode.HALF_UP),
                orders.countByStatus(SalesStatus.DRAFT) + orders.countByStatus(SalesStatus.PENDING),
                orders.countByStatus(SalesStatus.CONFIRMED) + orders.countByStatus(SalesStatus.PROCESSING)
                        + orders.countByStatus(SalesStatus.PARTIALLY_FULFILLED),
                orders.countByStatus(SalesStatus.FULFILLED), orders.countByStatus(SalesStatus.CANCELLED),
                productMetrics.values().stream().sorted(Comparator.comparingLong((ProductMetric metric) -> metric.quantity).reversed())
                        .limit(10).map(metric -> new ProductPoint(metric.name, metric.category, metric.quantity, metric.revenue)).toList(),
                customerTotals.entrySet().stream().sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                        .limit(10).map(entry -> new CustomerPoint(entry.getKey(), entry.getValue())).toList(),
                categoryTotals.entrySet().stream().sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                        .map(entry -> new CategoryPoint(entry.getKey(), entry.getValue())).toList(), trends);
    }

    private String bucket(LocalDate date, LocalDate start, String period) {
        return switch (period) {
            case "WEEK" -> {
                long offset = java.time.temporal.ChronoUnit.DAYS.between(start, date);
                yield "Week of " + start.plusDays((offset / 7) * 7);
            }
            case "MONTH" -> YearMonth.from(date).toString();
            default -> date.toString();
        };
    }

    private static final class ProductMetric {
        private final Long id;
        private final String name;
        private final String category;
        private long quantity;
        private BigDecimal revenue = BigDecimal.ZERO;
        private ProductMetric(Long id, String name, String category) {
            this.id = id;
            this.name = name;
            this.category = category;
        }
    }

    public record SalesAnalytics(BigDecimal totalRevenue, long pendingOrders, long activeOrders, long fulfilledOrders,
                                 long cancelledOrders, List<ProductPoint> topProducts, List<CustomerPoint> topCustomers,
                                 List<CategoryPoint> salesByCategory, List<TrendPoint> dailyTrend) {}
    public record ProductPoint(String product, String category, long quantity, BigDecimal revenue) {}
    public record CustomerPoint(String customer, BigDecimal revenue) {}
    public record CategoryPoint(String category, BigDecimal revenue) {}
    public record TrendPoint(String date, BigDecimal revenue) {}
}
