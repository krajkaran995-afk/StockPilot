package com.stockpilot.orders;

import static org.junit.jupiter.api.Assertions.*;

import com.stockpilot.catalog.Category;
import com.stockpilot.catalog.Product;
import com.stockpilot.contact.Supplier;
import com.stockpilot.user.Role;
import com.stockpilot.user.UserEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class PurchaseOrderTest {
    private final Product product = new Product("PO-PRICE", "Purchase product", null, new Category("PO category", null),
            "each", new BigDecimal("4.00"), new BigDecimal("8.00"), 2);
    private final Supplier supplier = new Supplier("Test supplier", null, null, null, null, null);
    private final UserEntity user = new UserEntity("Manager", "manager@example.test", "hash", Role.MANAGER);

    @Test
    void totalsIncludeTaxAndDiscountAndDraftCanBeEdited() {
        PurchaseOrder order = new PurchaseOrder("PO-TEST-1", supplier, user, LocalDate.now().plusDays(3), null);
        order.replaceDraft(supplier, LocalDate.now().plusDays(5), "notes",
                List.of(new PurchaseOrderItem(product, 3, new BigDecimal("10.00"))), new BigDecimal("2.50"), new BigDecimal("1.50"));
        assertEquals(new BigDecimal("30.00"), order.getSubtotal());
        assertEquals(new BigDecimal("31.00"), order.getTotal());
        assertEquals(1, order.getItems().size());
    }

    @Test
    void discountsCannotMakeOrderTotalNegative() {
        PurchaseOrder order = new PurchaseOrder("PO-TEST-2", supplier, user, null, null);
        assertThrows(IllegalArgumentException.class, () -> order.replaceDraft(supplier, null, null,
                List.of(new PurchaseOrderItem(product, 1, new BigDecimal("1.00"))), BigDecimal.ZERO, new BigDecimal("2.00")));
    }

    @Test
    void submittedOrderRequiresApprovalBeforeReceiving() {
        PurchaseOrder order = new PurchaseOrder("PO-TEST-3", supplier, user, null, null);
        order.addItem(new PurchaseOrderItem(product, 2, new BigDecimal("4.00")));
        order.submit();
        assertEquals(PurchaseStatus.PENDING, order.getStatus());
        order.approve(user);
        order.markReceived(false);
        assertEquals(PurchaseStatus.PARTIALLY_RECEIVED, order.getStatus());
    }
}
