package com.stockpilot.invoice;

import com.stockpilot.contact.Supplier;
import com.stockpilot.orders.PurchaseOrder;
import com.stockpilot.user.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;

@Entity
@Table(name = "supplier_bills")
public class SupplierBill {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id", nullable = false, unique = true)
    private PurchaseOrder purchaseOrder;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recorded_by", nullable = false)
    private UserEntity recordedBy;
    @Column(name = "supplier_invoice_number", nullable = false, length = 120)
    private String supplierInvoiceNumber;
    @Column(name = "issued_date", nullable = false)
    private LocalDate issuedDate;
    @Column(name = "due_date")
    private LocalDate dueDate;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected SupplierBill() {}

    public SupplierBill(Supplier supplier, PurchaseOrder purchaseOrder, UserEntity recordedBy,
                        String supplierInvoiceNumber, LocalDate issuedDate, LocalDate dueDate, BigDecimal amount) {
        this.supplier = supplier;
        this.purchaseOrder = purchaseOrder;
        this.recordedBy = recordedBy;
        this.supplierInvoiceNumber = supplierInvoiceNumber;
        this.issuedDate = issuedDate;
        this.dueDate = dueDate;
        this.amount = amount;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Supplier getSupplier() { return supplier; }
    public PurchaseOrder getPurchaseOrder() { return purchaseOrder; }
    public UserEntity getRecordedBy() { return recordedBy; }
    public String getSupplierInvoiceNumber() { return supplierInvoiceNumber; }
    public LocalDate getIssuedDate() { return issuedDate; }
    public LocalDate getDueDate() { return dueDate; }
    public BigDecimal getAmount() { return amount; }
    public Instant getCreatedAt() { return createdAt; }
}
