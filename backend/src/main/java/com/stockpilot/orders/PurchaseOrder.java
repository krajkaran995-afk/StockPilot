package com.stockpilot.orders;

import com.stockpilot.common.AuditedEntity;
import com.stockpilot.contact.Supplier;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "purchase_orders")
public class PurchaseOrder extends AuditedEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private UserEntity createdBy;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PurchaseStatus status = PurchaseStatus.DRAFT;
    @Column(name = "expected_delivery_date")
    private LocalDate expectedDeliveryDate;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;
    @Column(name = "tax_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;
    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private UserEntity approvedBy;
    @Column(name = "approved_at")
    private java.time.Instant approvedAt;
    @Column(length = 1000)
    private String notes;
    @OneToMany(mappedBy = "purchaseOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PurchaseOrderItem> items = new ArrayList<>();

    protected PurchaseOrder() {}
    public PurchaseOrder(String orderNumber, Supplier supplier, UserEntity createdBy, LocalDate expectedDeliveryDate, String notes) {
        this.orderNumber = orderNumber;
        this.supplier = supplier;
        this.createdBy = createdBy;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.notes = notes;
        this.total = BigDecimal.ZERO;
    }
    public void addItem(PurchaseOrderItem item) { item.setPurchaseOrder(this); items.add(item); recalculate(); }
    public void replaceDraft(Supplier supplier, LocalDate expectedDeliveryDate, String notes, List<PurchaseOrderItem> replacement,
                             BigDecimal taxAmount, BigDecimal discountAmount) {
        if (status != PurchaseStatus.DRAFT) throw new IllegalStateException("Only draft purchase orders can be edited.");
        items.clear(); this.supplier = supplier; this.expectedDeliveryDate = expectedDeliveryDate; this.notes = notes;
        this.taxAmount = validAmount(taxAmount, "Tax"); this.discountAmount = validAmount(discountAmount, "Discount");
        replacement.forEach(this::addItem); recalculate();
    }
    public void approve(UserEntity actor) {
        if (status != PurchaseStatus.SUBMITTED && status != PurchaseStatus.PENDING) throw new IllegalStateException("Only pending purchase orders can be approved.");
        status = PurchaseStatus.APPROVED; approvedBy = actor; approvedAt = java.time.Instant.now();
    }
    public void submit() {
        if (status != PurchaseStatus.DRAFT || items.isEmpty()) throw new IllegalStateException("Only a non-empty draft purchase order can be submitted.");
        status = PurchaseStatus.PENDING;
    }
    public void markReceived(boolean complete) {
        if (status != PurchaseStatus.APPROVED && status != PurchaseStatus.PARTIALLY_RECEIVED) throw new IllegalStateException("This purchase order cannot receive goods.");
        status = complete ? PurchaseStatus.RECEIVED : PurchaseStatus.PARTIALLY_RECEIVED;
    }
    public void cancel() {
        if ((status != PurchaseStatus.DRAFT && status != PurchaseStatus.SUBMITTED && status != PurchaseStatus.PENDING && status != PurchaseStatus.APPROVED)
                || items.stream().anyMatch(item -> item.getReceivedQuantity() > 0)) {
            throw new IllegalStateException("This purchase order cannot be cancelled after goods have been received.");
        }
        status = PurchaseStatus.CANCELLED;
    }
    public Long getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public Supplier getSupplier() { return supplier; }
    public UserEntity getCreatedBy() { return createdBy; }
    public PurchaseStatus getStatus() { return status; }
    public LocalDate getExpectedDeliveryDate() { return expectedDeliveryDate; }
    public BigDecimal getTotal() { return total; }
    public String getNotes() { return notes; }
    public List<PurchaseOrderItem> getItems() { return items; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    private void recalculate() {
        subtotal = items.stream().map(item -> item.getUnitCost().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, java.math.RoundingMode.HALF_UP);
        total = subtotal.add(taxAmount).subtract(discountAmount).setScale(2, java.math.RoundingMode.HALF_UP);
        if (total.signum() < 0) throw new IllegalArgumentException("Discount cannot exceed subtotal plus tax.");
        if (subtotal.precision() - subtotal.scale() > 10 || total.precision() - total.scale() > 10) {
            throw new IllegalArgumentException("Purchase order totals exceed the supported currency range.");
        }
    }
    private static BigDecimal validAmount(BigDecimal value, String name) {
        BigDecimal amount = value == null ? BigDecimal.ZERO : value;
        if (amount.signum() < 0 || amount.scale() > 2) throw new IllegalArgumentException(name + " must be non-negative with at most two decimal places.");
        return amount;
    }
}
