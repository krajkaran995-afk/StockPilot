package com.stockpilot.orders;

import com.stockpilot.common.AuditedEntity;
import com.stockpilot.contact.Customer;
import com.stockpilot.user.UserEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales_orders")
public class SalesOrder extends AuditedEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private UserEntity createdBy;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private SalesStatus status = SalesStatus.DRAFT;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;
    @Column(name = "tax_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;
    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;
    @OneToMany(mappedBy = "salesOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SalesOrderItem> items = new ArrayList<>();

    protected SalesOrder() {}
    public SalesOrder(String orderNumber, Customer customer, UserEntity createdBy) {
        this.orderNumber = orderNumber; this.customer = customer; this.createdBy = createdBy; this.total = BigDecimal.ZERO;
    }
    public void addItem(SalesOrderItem item) {
        item.setSalesOrder(this);
        items.add(item);
        recalculate();
    }
    public void replaceDraft(Customer customer, List<SalesOrderItem> replacement, BigDecimal tax, BigDecimal discount) {
        if (status != SalesStatus.DRAFT) throw new IllegalStateException("Only draft sales orders can be edited.");
        items.clear();
        this.customer = customer;
        this.taxAmount = validAmount(tax, "Tax");
        this.discountAmount = validAmount(discount, "Discount");
        replacement.forEach(this::addItem);
        recalculate();
    }
    public void submit() {
        if (status != SalesStatus.DRAFT || items.isEmpty()) throw new IllegalStateException("Only a non-empty draft order can be submitted.");
        status = SalesStatus.PENDING;
    }
    public void confirm() {
        if ((status != SalesStatus.DRAFT && status != SalesStatus.PENDING) || items.isEmpty()) throw new IllegalStateException("Only a non-empty pending order can be confirmed.");
        status = SalesStatus.CONFIRMED;
    }
    public void startProcessing() {
        if (status != SalesStatus.CONFIRMED) throw new IllegalStateException("Only confirmed orders can enter processing.");
        status = SalesStatus.PROCESSING;
    }
    public void recordFulfillment() {
        if (status != SalesStatus.CONFIRMED && status != SalesStatus.PROCESSING && status != SalesStatus.PARTIALLY_FULFILLED) {
            throw new IllegalStateException("Only confirmed orders can be fulfilled.");
        }
        status = items.stream().allMatch(item -> item.getFulfilledQuantity() == item.getQuantity())
                ? SalesStatus.FULFILLED : SalesStatus.PARTIALLY_FULFILLED;
    }
    public void fulfill() {
        if (status != SalesStatus.CONFIRMED && status != SalesStatus.PROCESSING && status != SalesStatus.PARTIALLY_FULFILLED) throw new IllegalStateException("Only a confirmed order can be fulfilled.");
        if (items.stream().anyMatch(item -> item.getFulfilledQuantity() != item.getQuantity())) {
            throw new IllegalStateException("All quantities must be fulfilled before completing the order.");
        }
        status = SalesStatus.FULFILLED;
    }
    public void cancel() {
        if (status != SalesStatus.DRAFT && status != SalesStatus.PENDING && status != SalesStatus.CONFIRMED
                && status != SalesStatus.PROCESSING && status != SalesStatus.PARTIALLY_FULFILLED) throw new IllegalStateException("This order cannot be cancelled.");
        status = SalesStatus.CANCELLED;
    }
    public Long getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public Customer getCustomer() { return customer; }
    public UserEntity getCreatedBy() { return createdBy; }
    public SalesStatus getStatus() { return status; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public List<SalesOrderItem> getItems() { return items; }
    private void recalculate() {
        subtotal = items.stream().map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, java.math.RoundingMode.HALF_UP);
        total = subtotal.add(taxAmount).subtract(discountAmount).setScale(2, java.math.RoundingMode.HALF_UP);
        if (total.signum() < 0) throw new IllegalArgumentException("Discount cannot exceed subtotal plus tax.");
        if (subtotal.precision() - subtotal.scale() > 10 || total.precision() - total.scale() > 10) {
            throw new IllegalArgumentException("Sales order totals exceed the supported currency range.");
        }
    }
    private static BigDecimal validAmount(BigDecimal value, String name) {
        BigDecimal amount = value == null ? BigDecimal.ZERO : value;
        if (amount.signum() < 0 || amount.scale() > 2 || amount.precision() - amount.scale() > 10) {
            throw new IllegalArgumentException(name + " must be non-negative with at most two decimals.");
        }
        return amount;
    }
}
