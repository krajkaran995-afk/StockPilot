package com.stockpilot.invoice;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoicePaymentReversalRepository extends JpaRepository<InvoicePaymentReversal, Long> {
    boolean existsByPayment_Id(Long paymentId);
}
