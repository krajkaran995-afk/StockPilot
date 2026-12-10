package com.stockpilot.invoice;

import com.stockpilot.user.UserEntity;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "invoice_payments")
public class InvoicePayment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recorded_by", nullable = false)
    private UserEntity recordedBy;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private PaymentMethod method;
    @Column(name = "transaction_reference", length = 120)
    private String transactionReference;
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 64)
    private String idempotencyKey;
    @Column(name = "paid_at", nullable = false)
    private Instant paidAt;
    @OneToOne(mappedBy = "payment", fetch = FetchType.LAZY)
    private InvoicePaymentReversal reversal;

    protected InvoicePayment() {}

    public InvoicePayment(Invoice invoice, UserEntity recordedBy, BigDecimal amount, PaymentMethod method,
                         String transactionReference, String idempotencyKey, Instant paidAt) {
        this.invoice = invoice;
        this.recordedBy = recordedBy;
        this.amount = amount;
        this.method = method;
        this.transactionReference = transactionReference;
        this.idempotencyKey = idempotencyKey;
        this.paidAt = paidAt;
    }

    public Long getId() { return id; }
    public Invoice getInvoice() { return invoice; }
    public UserEntity getRecordedBy() { return recordedBy; }
    public BigDecimal getAmount() { return amount; }
    public PaymentMethod getMethod() { return method; }
    public String getTransactionReference() { return transactionReference; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Instant getPaidAt() { return paidAt; }
    public boolean isReversed() { return reversal != null; }
}
