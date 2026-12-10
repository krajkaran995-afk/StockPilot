package com.stockpilot.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProductInvariantTest {
    private Product product(int quantity) {
        return new Product("TEST-1", "Test item", null, new Category("Test", null), "each",
                new BigDecimal("2.00"), new BigDecimal("5.00"), 2) {
        };
    }

    @Test
    void reservationsCannotExceedAvailableStockAndFulfilmentKeepsInvariant() {
        Product product = product(5);
        product.receive(5);
        product.reserve(4);
        assertEquals(1, product.getQuantityOnHand() - product.getQuantityReserved());
        assertThrows(IllegalStateException.class, () -> product.reserve(2));
        product.fulfill(4);
        assertEquals(1, product.getQuantityOnHand());
        assertEquals(0, product.getQuantityReserved());
        assertThrows(IllegalStateException.class, () -> product.adjust(-2));
    }

    @Test
    void releasesRestoreAvailabilityWithoutChangingOnHandQuantity() {
        Product product = product(0);
        product.receive(3);
        product.reserve(2);
        product.release(2);
        assertEquals(3, product.getQuantityOnHand());
        assertEquals(0, product.getQuantityReserved());
    }

    @Test
    void negativeAndZeroAdjustmentsRespectAvailableStock() {
        Product product = product(0);
        product.receive(5);
        product.reserve(3);
        assertThrows(IllegalStateException.class, () -> product.adjust(-3));
        product.adjust(-1);
        assertEquals(4, product.getQuantityOnHand());
        assertEquals(3, product.getQuantityReserved());
        assertThrows(IllegalStateException.class, () -> product.adjust(-2));
        assertThrows(IllegalArgumentException.class, () -> product.adjust(0));
    }

    @Test
    void adjustmentCannotOverflowSupportedStockQuantity() {
        Product product = product(0);
        product.receive(Integer.MAX_VALUE);
        assertThrows(IllegalArgumentException.class, () -> product.adjust(1));
        assertThrows(IllegalArgumentException.class, () -> product.receive(1));
        assertEquals(Integer.MAX_VALUE, product.getQuantityOnHand());
    }
}
