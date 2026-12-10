package com.stockpilot.orders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.stockpilot.catalog.Category;
import com.stockpilot.catalog.Product;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PurchaseOrderItemTest {
    @Test
    void partialReceiptsTrackOutstandingQuantity() {
        Product product = new Product("PO-TEST", "Purchase item", null,
                new Category("Test", null), "each", new BigDecimal("2.00"),
                new BigDecimal("5.00"), 2);
        PurchaseOrderItem item = new PurchaseOrderItem(product, 10, new BigDecimal("2.00"));

        item.receive(4);
        assertEquals(4, item.getReceivedQuantity());

        item.receive(6);
        assertEquals(10, item.getReceivedQuantity());
        assertThrows(IllegalStateException.class, () -> item.receive(1));
    }

    @Test
    void zeroAndNegativeReceiptsAreRejected() {
        Product product = new Product("PO-TEST-2", "Purchase item", null,
                new Category("Test", null), "each", new BigDecimal("2.00"),
                new BigDecimal("5.00"), 2);
        PurchaseOrderItem item = new PurchaseOrderItem(product, 5, new BigDecimal("2.00"));

        assertThrows(IllegalStateException.class, () -> item.receive(0));
        assertThrows(IllegalStateException.class, () -> item.receive(-2));
    }
}
