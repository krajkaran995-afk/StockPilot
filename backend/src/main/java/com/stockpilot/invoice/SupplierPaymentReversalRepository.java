package com.stockpilot.invoice;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierPaymentReversalRepository extends JpaRepository<SupplierPaymentReversal, Long> {
    boolean existsByPayment_Id(Long paymentId);
}
