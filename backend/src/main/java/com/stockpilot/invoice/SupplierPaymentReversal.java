package com.stockpilot.invoice;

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
import java.time.Instant;

@Entity
@Table(name = "supplier_payment_reversals")
public class SupplierPaymentReversal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, unique = true)
    private SupplierPayment payment;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reversed_by", nullable = false)
    private UserEntity reversedBy;
    @Column(nullable = false, length = 500)
    private String reason;
    @Column(name = "reversed_at", nullable = false)
    private Instant reversedAt;

    protected SupplierPaymentReversal() {}

    public SupplierPaymentReversal(SupplierPayment payment, UserEntity reversedBy, String reason) {
        this.payment = payment;
        this.reversedBy = reversedBy;
        this.reason = reason;
        this.reversedAt = Instant.now();
    }
}
