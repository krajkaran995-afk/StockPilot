package com.stockpilot.orders;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierReturnRepository extends JpaRepository<SupplierReturn, Long> {
    java.util.List<SupplierReturn> findByOrder_IdOrderByReturnedAtDesc(Long orderId);
    @Query("select coalesce(sum(r.quantity), 0) from SupplierReturn r where r.item.id = :itemId")
    long sumQuantityByItemId(@Param("itemId") Long itemId);
}
