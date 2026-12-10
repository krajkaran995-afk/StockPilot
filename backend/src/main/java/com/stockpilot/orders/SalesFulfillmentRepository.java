package com.stockpilot.orders;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SalesFulfillmentRepository extends JpaRepository<SalesFulfillment, Long> {
    List<SalesFulfillment> findByOrder_IdOrderByFulfilledAtDesc(Long orderId);
}
