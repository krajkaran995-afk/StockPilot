package com.stockpilot.invoice;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierPaymentRepository extends JpaRepository<SupplierPayment, Long> {
    boolean existsByIdempotencyKey(String idempotencyKey);
    boolean existsByBill_IdAndTransactionReferenceIgnoreCase(Long billId, String reference);
    @EntityGraph(attributePaths = "reversal")
    List<SupplierPayment> findByBill_IdOrderByPaidAtDesc(Long billId);
    @Query("select coalesce(sum(p.amount), 0) from SupplierPayment p where p.bill.id = :billId and not exists (select r.id from SupplierPaymentReversal r where r.payment = p)")
    java.math.BigDecimal sumActiveByBillId(@Param("billId") Long billId);
    @Query("select coalesce(sum(p.amount), 0) from SupplierPayment p where not exists (select r.id from SupplierPaymentReversal r where r.payment = p)")
    java.math.BigDecimal sumAllActive();
    @Query("select p.bill.id, sum(p.amount) from SupplierPayment p where p.bill.id in :billIds " +
            "and not exists (select r.id from SupplierPaymentReversal r where r.payment = p) group by p.bill.id")
    List<Object[]> sumActiveGroupedByBillIds(@Param("billIds") java.util.Collection<Long> billIds);
    Optional<SupplierPayment> findByIdAndBill_Id(Long id, Long billId);
}
