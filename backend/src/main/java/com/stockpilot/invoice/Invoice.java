package com.stockpilot.invoice;

import com.stockpilot.orders.SalesOrder;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "invoices")
public class Invoice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "invoice_number", nullable = false, unique = true, length = 40)
    private String invoiceNumber;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sales_order_id", nullable = false, unique = true)
    private SalesOrder salesOrder;
    @Column(name = "issued_at")
    private Instant issuedAt;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;
    @Column(name = "tax_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal taxAmount;
    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount;
    @Column(name = "billing_address", length = 500)
    private String billingAddress;
    @Column(name = "due_date")
    private LocalDate dueDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private InvoiceStatus status = InvoiceStatus.DRAFT;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;
    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InvoiceItem> items = new ArrayList<>();
    protected Invoice() {}
    public Invoice(String invoiceNumber, SalesOrder salesOrder) {
        this.invoiceNumber = invoiceNumber; this.salesOrder = salesOrder;
        this.subtotal = salesOrder.getSubtotal();
        this.taxAmount = salesOrder.getTaxAmount();
        this.discountAmount = salesOrder.getDiscountAmount();
        this.total = salesOrder.getTotal();
        this.billingAddress = salesOrder.getCustomer().getBillingAddress();
        this.issuedAt = null;
        this.status = InvoiceStatus.DRAFT;
        for (var salesItem : salesOrder.getItems()) {
            addItem(new InvoiceItem(salesItem.getProduct(), salesItem.getQuantity(), salesItem.getUnitPrice()));
        }
    }
    public void issue(LocalDate dueDate) {
        if (status != InvoiceStatus.DRAFT) throw new IllegalStateException("Only a draft invoice can be issued.");
        if (dueDate != null && dueDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Invoice due date cannot be before its issue date.");
        }
        this.issuedAt = Instant.now();
        this.dueDate = dueDate;
        this.status = InvoiceStatus.ISSUED;
    }
    public void updatePaymentStatus(BigDecimal paid, LocalDate today) {
        if (status == InvoiceStatus.DRAFT || status == InvoiceStatus.CANCELLED) return;
        if (paid.compareTo(total) >= 0) status = InvoiceStatus.PAID;
        else if (dueDate != null && dueDate.isBefore(today)) status = InvoiceStatus.OVERDUE;
        else if (paid.signum() > 0) status = InvoiceStatus.PARTIALLY_PAID;
        else status = InvoiceStatus.ISSUED;
    }
    public void cancel(BigDecimal paid) {
        if (status == InvoiceStatus.CANCELLED) return;
        if (status == InvoiceStatus.PAID || paid.signum() > 0) {
            throw new IllegalStateException("An invoice with recorded payments cannot be cancelled.");
        }
        status = InvoiceStatus.CANCELLED;
    }
    private void addItem(InvoiceItem item) { item.setInvoice(this); items.add(item); }
    public Long getId() { return id; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public SalesOrder getSalesOrder() { return salesOrder; }
    public Instant getIssuedAt() { return issuedAt; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public String getBillingAddress() { return billingAddress; }
    public LocalDate getDueDate() { return dueDate; }
    public InvoiceStatus getStatus() { return status; }
    public BigDecimal getTotal() { return total; }
    public List<InvoiceItem> getItems() { return items; }
}
