package com.stockpilot.orders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

import com.stockpilot.audit.AuditService;
import com.stockpilot.catalog.Category;
import com.stockpilot.catalog.Product;
import com.stockpilot.catalog.ProductRepository;
import com.stockpilot.contact.CustomerRepository;
import com.stockpilot.contact.Supplier;
import com.stockpilot.contact.SupplierRepository;
import com.stockpilot.inventory.MovementType;
import com.stockpilot.inventory.StockMovement;
import com.stockpilot.inventory.StockMovementRepository;
import com.stockpilot.notification.NotificationService;
import com.stockpilot.user.Role;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PurchaseReceivingTest {
    @Mock PurchaseOrderRepository purchases;
    @Mock SalesOrderRepository sales;
    @Mock ProductRepository products;
    @Mock SupplierRepository suppliers;
    @Mock CustomerRepository customers;
    @Mock UserRepository users;
    @Mock StockMovementRepository movements;
    @Mock NotificationService notifications;
    @Mock AuditService audit;
    @Mock PurchaseReceiptRepository receiptHistory;
    @Mock SupplierReturnRepository supplierReturns;
    @Mock SalesOrderStatusHistoryRepository statusHistory;
    @Mock SalesFulfillmentRepository salesFulfillments;
    @Mock CustomerReturnRepository customerReturns;
    @InjectMocks OrderService service;

    private Product product;
    private PurchaseOrder order;
    private PurchaseOrderItem item;
    private UserEntity actor;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        product = new Product("RECEIVE-1", "Received product", null, new Category("Purchase", null),
                "each", new BigDecimal("2.00"), new BigDecimal("5.00"), 2);
        set(product, "id", 91L);
        product.receive(1);
        Supplier supplier = new Supplier("Supplier", null, null, null, null, null);
        actor = new UserEntity("Warehouse operator", "warehouse@example.test", "hash", Role.INVENTORY_STAFF);
        order = new PurchaseOrder("PO-RECEIVE-1", supplier, actor, LocalDate.now().plusDays(2), null);
        item = new PurchaseOrderItem(product, 5, new BigDecimal("2.00"));
        set(item, "id", 92L);
        order.addItem(item);
        order.submit();
        order.approve(actor);
        set(order, "id", 93L);
        when(purchases.findByIdForUpdate(93L)).thenReturn(Optional.of(order));
        when(users.findByEmailIgnoreCase("warehouse@example.test")).thenReturn(Optional.of(actor));
        lenient().when(products.findByIdForUpdate(91L)).thenReturn(Optional.of(product));
        lenient().when(receiptHistory.save(any(PurchaseReceipt.class))).thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(supplierReturns.save(any(SupplierReturn.class))).thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(movements.save(any(StockMovement.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void partialReceiptUpdatesInventoryAndCreatesImmutableReceiptAndMovement() {
        OrderService.ReceivingResponse response = service.receive(93L,
                new OrderService.ReceiptRequest(List.of(new OrderService.ReceiptLine(92L, 2))),
                "warehouse@example.test");
        assertEquals(3, product.getQuantityOnHand());
        assertEquals(2, item.getReceivedQuantity());
        assertEquals(PurchaseStatus.PARTIALLY_RECEIVED, order.getStatus());
        assertEquals("PARTIALLY_RECEIVED", response.status());
        verify(receiptHistory).save(any(PurchaseReceipt.class));
        verify(movements).save(org.mockito.ArgumentMatchers.argThat(movement ->
                movement.getType() == MovementType.RECEIPT && movement.getQuantity() == 2));
    }

    @Test
    void overReceiptIsRejectedBeforeStockOrHistoryChanges() {
        assertThrows(IllegalStateException.class, () -> service.receive(93L,
                new OrderService.ReceiptRequest(List.of(new OrderService.ReceiptLine(92L, 6))),
                "warehouse@example.test"));
        assertEquals(1, product.getQuantityOnHand());
        assertEquals(0, item.getReceivedQuantity());
        verify(receiptHistory, never()).save(any(PurchaseReceipt.class));
        verify(movements, never()).save(any(StockMovement.class));
    }

    @Test
    void supplierReturnReducesStockAndCannotExceedUnreturnedReceipts() {
        service.receive(93L, new OrderService.ReceiptRequest(List.of(new OrderService.ReceiptLine(92L, 5))),
                "warehouse@example.test");
        when(supplierReturns.sumQuantityByItemId(92L)).thenReturn(0L);
        service.returnGoods(93L, new OrderService.ReturnRequest(92L, 2, "Damaged in transit"),
                "warehouse@example.test");
        assertEquals(4, product.getQuantityOnHand());
        assertEquals(PurchaseStatus.RECEIVED, order.getStatus());

        when(supplierReturns.sumQuantityByItemId(92L)).thenReturn(2L);
        assertThrows(IllegalArgumentException.class, () -> service.returnGoods(93L,
                new OrderService.ReturnRequest(92L, 4, "Excess return"), "warehouse@example.test"));
        assertEquals(4, product.getQuantityOnHand());
    }

    private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
