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
import com.stockpilot.contact.Customer;
import com.stockpilot.contact.CustomerRepository;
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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SalesOrderLifecycleTest {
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
    @Mock SalesFulfillmentRepository fulfillments;
    @Mock CustomerReturnRepository customerReturns;
    @InjectMocks OrderService service;

    private Product product;
    private SalesOrder order;
    private SalesOrderItem item;
    private UserEntity actor;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        product = new Product("SALE-1", "Sales item", null, new Category("Sales", null),
                "each", new BigDecimal("2.00"), new BigDecimal("8.00"), 2);
        set(product, "id", 41L);
        product.receive(10);
        product.reserve(4);
        Customer customer = new Customer("Customer", null, null, null);
        set(customer, "id", 5L);
        actor = new UserEntity("Sales operator", "sales@example.test", "hash", Role.MANAGER);
        order = new SalesOrder("SO-TEST-1", customer, actor);
        item = new SalesOrderItem(product, 4, new BigDecimal("8.00"));
        set(item, "id", 51L);
        order.addItem(item);
        order.confirm();
        set(order, "id", 91L);
        when(sales.findByIdForUpdate(91L)).thenReturn(Optional.of(order));
        when(users.findByEmailIgnoreCase("sales@example.test")).thenReturn(Optional.of(actor));
        lenient().when(products.findByIdForUpdate(41L)).thenReturn(Optional.of(product));
        lenient().when(movements.save(any(StockMovement.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void partialThenCompleteFulfillmentOnlyConsumesRequestedReservedUnits() {
        service.fulfill(91L, new OrderService.FulfillmentRequest(
                List.of(new OrderService.FulfillmentLine(51L, 2))), "sales@example.test");
        assertEquals(8, product.getQuantityOnHand());
        assertEquals(2, product.getQuantityReserved());
        assertEquals(2, item.getFulfilledQuantity());
        assertEquals(SalesStatus.PARTIALLY_FULFILLED, order.getStatus());

        service.fulfill(91L, null, "sales@example.test");
        assertEquals(6, product.getQuantityOnHand());
        assertEquals(0, product.getQuantityReserved());
        assertEquals(4, item.getFulfilledQuantity());
        assertEquals(SalesStatus.FULFILLED, order.getStatus());
        verify(fulfillments, org.mockito.Mockito.times(2)).save(any(SalesFulfillment.class));
    }

    @Test
    void rejectsFulfillmentAboveRemainingQuantityWithoutStockMovement() {
        assertThrows(IllegalArgumentException.class, () -> service.fulfill(91L,
                new OrderService.FulfillmentRequest(List.of(new OrderService.FulfillmentLine(51L, 5))),
                "sales@example.test"));
        assertEquals(10, product.getQuantityOnHand());
        assertEquals(4, product.getQuantityReserved());
        verify(movements, never()).save(any(StockMovement.class));
    }

    @Test
    void cancellationAfterPartialFulfillmentReleasesOnlyUnfulfilledReservation() {
        service.fulfill(91L, new OrderService.FulfillmentRequest(
                List.of(new OrderService.FulfillmentLine(51L, 1))), "sales@example.test");
        service.cancel(91L, "sales@example.test");
        assertEquals(9, product.getQuantityOnHand());
        assertEquals(0, product.getQuantityReserved());
        assertEquals(SalesStatus.CANCELLED, order.getStatus());
        verify(movements).save(org.mockito.ArgumentMatchers.argThat(movement ->
                movement.getType() == MovementType.RELEASE && movement.getQuantity() == 3));
    }

    @Test
    void sellableReturnRestocksButDamagedReturnDoesNot() {
        service.fulfill(91L, null, "sales@example.test");
        when(customerReturns.sumQuantityByItemId(51L)).thenReturn(0L);
        when(customerReturns.save(any(CustomerReturn.class))).thenAnswer(invocation -> invocation.getArgument(0));
        service.returnSales(91L, new OrderService.SalesReturnRequest(51L, 1,
                CustomerReturnCondition.SELLABLE, "Unopened"), "sales@example.test");
        assertEquals(7, product.getQuantityOnHand());
        service.returnSales(91L, new OrderService.SalesReturnRequest(51L, 1,
                CustomerReturnCondition.DAMAGED, "Damaged"), "sales@example.test");
        assertEquals(7, product.getQuantityOnHand());
    }

    private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
