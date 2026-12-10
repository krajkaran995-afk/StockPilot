package com.stockpilot.inventory;

import com.stockpilot.audit.AuditService;
import com.stockpilot.catalog.Product;
import com.stockpilot.catalog.ProductRepository;
import com.stockpilot.catalog.Category;
import com.stockpilot.notification.NotificationService;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {
    @Mock ProductRepository products;
    @Mock StockMovementRepository movements;
    @Mock UserRepository users;
    @Mock NotificationService notifications;
    @Mock AuditService audit;
    @InjectMocks InventoryService inventory;
    private Product product;

    @BeforeEach
    void setUp() {
        product = new Product("STOCK-1", "Stock item", null, new Category("Category", null), "each",
                BigDecimal.ONE, BigDecimal.TEN, 2);
        product.receive(5);
    }

    @Test
    void rejectsZeroAdjustmentWithoutRecordingMovement() {
        assertThrows(IllegalArgumentException.class,
                () -> inventory.adjust(1L, 0, "count correction", "admin@example.test"));
        verify(movements, never()).save(org.mockito.ArgumentMatchers.any());
        verify(audit, never()).record(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void rejectsAdjustmentThatWouldMakeAvailableStockNegative() {
        when(products.findByIdForUpdate(1L)).thenReturn(Optional.of(product));
        when(users.findByEmailIgnoreCase("admin@example.test")).thenReturn(Optional.of(
                new UserEntity("Admin", "admin@example.test", "hash", com.stockpilot.user.Role.ADMIN)));
        assertThrows(IllegalStateException.class,
                () -> inventory.adjust(1L, -6, "damaged stock", "admin@example.test"));
        verify(movements, never()).save(org.mockito.ArgumentMatchers.any());
        verify(notifications, never()).evaluate(product);
        verify(audit, never()).record(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void successfulAdjustmentPersistsMovementNotificationAndAudit() {
        when(products.findByIdForUpdate(1L)).thenReturn(Optional.of(product));
        UserEntity actor = new UserEntity("Admin", "admin@example.test", "hash", com.stockpilot.user.Role.ADMIN);
        when(users.findByEmailIgnoreCase("admin@example.test")).thenReturn(Optional.of(actor));
        when(movements.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));
        inventory.adjust(1L, 2, "verified receipt correction", "admin@example.test");
        verify(movements).save(org.mockito.ArgumentMatchers.any(StockMovement.class));
        verify(notifications).evaluate(product);
        verify(audit).record(actor, "STOCK_ADJUSTED", "Product", product.getId(),
                "Quantity delta: 2; reason: verified receipt correction");
    }
}
