package com.stockpilot.orders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.stockpilot.catalog.Category;
import com.stockpilot.catalog.Product;
import com.stockpilot.contact.Customer;
import com.stockpilot.user.Role;
import com.stockpilot.user.UserEntity;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class SalesOrderTest {
    private final Product product = new Product("SO-PRICE", "Sales product", null,
            new Category("Sales category", null), "each", new BigDecimal("2.00"),
            new BigDecimal("12.00"), 2);
    private final Customer customer = new Customer("Test customer", null, null, null);
    private final UserEntity user = new UserEntity("Manager", "manager@example.test", "hash", Role.MANAGER);

    @Test
    void serverTotalsApplyTaxAndDiscountAndRejectNegativeTotal() {
        SalesOrder order = new SalesOrder("SO-TEST-TOTAL", customer, user);
        order.replaceDraft(customer, List.of(new SalesOrderItem(product, 3, new BigDecimal("12.00"))),
                new BigDecimal("2.50"), new BigDecimal("1.50"));
        assertEquals(new BigDecimal("36.00"), order.getSubtotal());
        assertEquals(new BigDecimal("37.00"), order.getTotal());
        assertThrows(IllegalArgumentException.class, () -> order.replaceDraft(customer,
                List.of(new SalesOrderItem(product, 1, new BigDecimal("12.00"))),
                BigDecimal.ZERO, new BigDecimal("13.00")));
    }

    @Test
    void statusTransitionsRequireApprovalBeforeFulfillment() {
        SalesOrder order = new SalesOrder("SO-TEST-STATUS", customer, user);
        order.addItem(new SalesOrderItem(product, 1, new BigDecimal("12.00")));
        assertThrows(IllegalStateException.class, order::startProcessing);
        order.submit();
        order.confirm();
        order.startProcessing();
        order.getItems().get(0).fulfill(1);
        order.recordFulfillment();
        assertEquals(SalesStatus.FULFILLED, order.getStatus());
    }
}
