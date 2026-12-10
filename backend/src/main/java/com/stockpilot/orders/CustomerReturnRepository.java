package com.stockpilot.orders;

import java.util.List;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerReturnRepository extends JpaRepository<CustomerReturn, Long> {
    List<CustomerReturn> findByOrder_IdOrderByReturnedAtDesc(Long orderId);
    @Query("select coalesce(sum(r.quantity), 0) from CustomerReturn r where r.item.id = :itemId")
    long sumQuantityByItemId(@Param("itemId") Long itemId);

    @Query("select r.item.id, sum(r.quantity) from CustomerReturn r where r.item.id in :itemIds group by r.item.id")
    List<Object[]> sumQuantitiesByItemIds(@Param("itemIds") Collection<Long> itemIds);
}
