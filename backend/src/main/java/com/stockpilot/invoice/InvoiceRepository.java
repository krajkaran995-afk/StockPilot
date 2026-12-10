package com.stockpilot.invoice;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    @Query(value = "select i from Invoice i join fetch i.salesOrder o join fetch o.customer c " +
            "where (:status is null or i.status = :status) and (:search is null or " +
            "lower(i.invoiceNumber) like lower(concat('%', :search, '%')) or " +
            "lower(o.orderNumber) like lower(concat('%', :search, '%')) or " +
            "lower(c.name) like lower(concat('%', :search, '%')))",
            countQuery = "select count(i) from Invoice i join i.salesOrder o join o.customer c " +
                    "where (:status is null or i.status = :status) and (:search is null or " +
                    "lower(i.invoiceNumber) like lower(concat('%', :search, '%')) or " +
                    "lower(o.orderNumber) like lower(concat('%', :search, '%')) or " +
                    "lower(c.name) like lower(concat('%', :search, '%')))")
    Page<Invoice> search(@Param("status") InvoiceStatus status, @Param("search") String search, Pageable pageable);
    @Query("select i from Invoice i join fetch i.salesOrder where i.id = :id")
    Optional<Invoice> findByIdWithOrder(@Param("id") Long id);
    boolean existsBySalesOrderId(Long salesOrderId);
    @Query("select coalesce(sum(i.total), 0) from Invoice i where i.status not in :excluded")
    java.math.BigDecimal sumTotalExcludingStatuses(@Param("excluded") java.util.Collection<InvoiceStatus> excluded);
    @Query("select coalesce(sum(case when i.total = 0 then 0 else i.taxAmount * " +
            "(select coalesce(sum(p.amount), 0) / i.total from InvoicePayment p where p.invoice = i " +
            "and not exists (select r.id from InvoicePaymentReversal r where r.payment = p)) end), 0) " +
            "from Invoice i where i.status not in :excluded")
    java.math.BigDecimal sumTaxPaidExcludingStatuses(@Param("excluded") java.util.Collection<InvoiceStatus> excluded);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> findByIdForUpdate(@Param("id") Long id);
}
