package com.stockpilot.orders;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from SalesOrder o where o.id = :id")
    Optional<SalesOrder> findByIdForUpdate(@Param("id") Long id);
    long countByStatus(SalesStatus status);
    List<SalesOrder> findByStatusAndCreatedAtAfterOrderByCreatedAtAsc(SalesStatus status, Instant createdAt);
    List<SalesOrder> findTop5ByOrderByCreatedAtDesc();
    Page<SalesOrder> findByStatusIn(Collection<SalesStatus> statuses, Pageable pageable);
    @Query(value = "select o from SalesOrder o where (:search is null or lower(o.orderNumber) like lower(concat('%', :search, '%')) or lower(o.customer.name) like lower(concat('%', :search, '%'))) and (:status is null or o.status = :status)",
           countQuery = "select count(o) from SalesOrder o where (:search is null or lower(o.orderNumber) like lower(concat('%', :search, '%')) or lower(o.customer.name) like lower(concat('%', :search, '%'))) and (:status is null or o.status = :status)")
    Page<SalesOrder> search(@Param("search") String search, @Param("status") SalesStatus status, Pageable pageable);
    java.util.List<SalesOrder> findAllByStatusIn(Collection<SalesStatus> statuses);
    Page<SalesOrder> findByCustomer_IdOrderByCreatedAtDesc(Long customerId, Pageable pageable);
    long countByCustomer_Id(Long customerId);
    long countByCustomer_IdAndStatusIn(Long customerId, Collection<SalesStatus> statuses);
    java.util.List<SalesOrder> findAllByCustomer_IdAndStatusIn(Long customerId, Collection<SalesStatus> statuses);
    @Query("select coalesce(sum(o.total), 0) from SalesOrder o where o.customer.id = :customerId and o.status in :statuses")
    java.math.BigDecimal sumTotalByCustomerAndStatuses(@Param("customerId") Long customerId,
                                                       @Param("statuses") Collection<SalesStatus> statuses);
}
