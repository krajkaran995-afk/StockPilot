package com.stockpilot.invoice;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

public interface SupplierBillRepository extends JpaRepository<SupplierBill, Long> {
    @Query("select coalesce(sum(b.amount), 0) from SupplierBill b")
    java.math.BigDecimal sumAllAmounts();
    @Query(value = "select b from SupplierBill b join fetch b.supplier join fetch b.purchaseOrder " +
            "where (:search is null or lower(b.supplierInvoiceNumber) like lower(concat('%', :search, '%')) " +
            "or lower(b.supplier.name) like lower(concat('%', :search, '%')))",
            countQuery = "select count(b) from SupplierBill b where (:search is null " +
                    "or lower(b.supplierInvoiceNumber) like lower(concat('%', :search, '%')) " +
                    "or lower(b.supplier.name) like lower(concat('%', :search, '%')))")
    Page<SupplierBill> search(@Param("search") String search, Pageable pageable);
    boolean existsByPurchaseOrder_Id(Long orderId);
    boolean existsBySupplier_IdAndSupplierInvoiceNumberIgnoreCase(Long supplierId, String invoiceNumber);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from SupplierBill b where b.id = :id")
    Optional<SupplierBill> findByIdForUpdate(@Param("id") Long id);
    java.util.List<SupplierBill> findAllBySupplier_Id(Long supplierId);
}
