package com.stockpilot.orders;

import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {
    @Query(value = "select p from PurchaseOrder p where (:search is null or lower(p.orderNumber) like lower(concat('%', :search, '%')) or lower(p.supplier.name) like lower(concat('%', :search, '%'))) and (:status is null or p.status = :status)",
           countQuery = "select count(p) from PurchaseOrder p where (:search is null or lower(p.orderNumber) like lower(concat('%', :search, '%')) or lower(p.supplier.name) like lower(concat('%', :search, '%'))) and (:status is null or p.status = :status)")
    Page<PurchaseOrder> search(@Param("search") String search, @Param("status") PurchaseStatus status, Pageable pageable);
    org.springframework.data.domain.Page<PurchaseOrder> findByStatusIn(java.util.Collection<PurchaseStatus> statuses, org.springframework.data.domain.Pageable pageable);
    java.util.List<PurchaseOrder> findAllByStatusIn(java.util.Collection<PurchaseStatus> statuses);
    org.springframework.data.domain.Page<PurchaseOrder> findBySupplier_Id(Long supplierId, org.springframework.data.domain.Pageable pageable);
    java.util.List<PurchaseOrder> findBySupplier_Id(Long supplierId);
    long countByStatus(PurchaseStatus status);
    java.util.List<PurchaseOrder> findTop5ByOrderByCreatedAtDesc();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PurchaseOrder o where o.id = :id")
    Optional<PurchaseOrder> findByIdForUpdate(@Param("id") Long id);
    java.util.List<PurchaseOrder> findByStatusAndCreatedAtAfterOrderByCreatedAtAsc(PurchaseStatus status, java.time.Instant createdAt);
}
