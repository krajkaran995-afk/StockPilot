package com.stockpilot.orders;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SalesOrderStatusHistoryRepository extends JpaRepository<SalesOrderStatusHistory, Long> {
    List<SalesOrderStatusHistory> findByOrder_IdOrderByChangedAtAsc(Long orderId);
}
