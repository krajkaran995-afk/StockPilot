package com.stockpilot.notification;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockpilot.catalog.Product;
import com.stockpilot.catalog.ProductRepository;
import java.util.List;
import org.junit.jupiter.api.Test;

class LowStockReminderSchedulerTest {
    @Test
    void scheduledReminderReevaluatesEveryCurrentlyLowProduct() {
        ProductRepository products = mock(ProductRepository.class);
        NotificationService notifications = mock(NotificationService.class);
        Product first = mock(Product.class);
        Product second = mock(Product.class);
        when(products.findLowStock()).thenReturn(List.of(first, second));

        new LowStockReminderScheduler(products, notifications).remindForCurrentLowStock();

        verify(notifications).evaluate(first);
        verify(notifications).evaluate(second);
    }
}
