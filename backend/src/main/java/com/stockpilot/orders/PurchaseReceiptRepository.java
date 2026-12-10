package com.stockpilot.orders;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PurchaseReceiptRepository extends JpaRepository<PurchaseReceipt, Long> {
    List<PurchaseReceipt> findByOrder_IdOrderByReceivedAtDesc(Long orderId);
}
