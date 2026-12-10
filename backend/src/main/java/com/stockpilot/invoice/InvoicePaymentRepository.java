package com.stockpilot.invoice;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoicePaymentRepository extends JpaRepository<InvoicePayment, Long> {
    boolean existsByIdempotencyKey(String idempotencyKey);
    boolean existsByInvoice_IdAndTransactionReferenceIgnoreCase(Long invoiceId, String reference);
    @EntityGraph(attributePaths = "reversal")
    List<InvoicePayment> findByInvoice_IdOrderByPaidAtDesc(Long invoiceId);
    @Query("select coalesce(sum(p.amount), 0) from InvoicePayment p where p.invoice.id = :invoiceId and not exists (select r.id from InvoicePaymentReversal r where r.payment = p)")
    java.math.BigDecimal sumActiveByInvoiceId(@Param("invoiceId") Long invoiceId);
    @Query("select coalesce(sum(p.amount), 0) from InvoicePayment p where not exists (select r.id from InvoicePaymentReversal r where r.payment = p)")
    java.math.BigDecimal sumAllActive();
    @Query("select p.invoice.id, sum(p.amount) from InvoicePayment p where p.invoice.id in :invoiceIds and not exists (select r.id from InvoicePaymentReversal r where r.payment = p) group by p.invoice.id")
    List<Object[]> sumActiveGroupedByInvoiceIds(@Param("invoiceIds") Collection<Long> invoiceIds);
    Optional<InvoicePayment> findByIdAndInvoice_Id(Long id, Long invoiceId);
}
