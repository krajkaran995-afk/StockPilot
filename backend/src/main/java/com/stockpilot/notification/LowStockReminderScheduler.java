package com.stockpilot.notification;

import com.stockpilot.catalog.ProductRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LowStockReminderScheduler {
    private final ProductRepository products;
    private final NotificationService notifications;

    public LowStockReminderScheduler(ProductRepository products, NotificationService notifications) {
        this.products = products;
        this.notifications = notifications;
    }

    @Scheduled(cron = "0 0 8 * * *", zone = "UTC")
    public void remindForCurrentLowStock() {
        products.findLowStock().forEach(notifications::evaluate);
    }
}
