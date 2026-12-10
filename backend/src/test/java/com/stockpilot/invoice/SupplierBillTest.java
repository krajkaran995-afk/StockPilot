package com.stockpilot.invoice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockpilot.audit.AuditService;
import com.stockpilot.contact.Supplier;
import com.stockpilot.orders.PurchaseOrder;
import com.stockpilot.orders.PurchaseOrderRepository;
import com.stockpilot.orders.PurchaseStatus;
import com.stockpilot.user.Role;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SupplierBillTest {
    @Mock SupplierBillRepository bills;
    @Mock PurchaseOrderRepository orders;
    @Mock SupplierPaymentRepository payments;
    @Mock SupplierPaymentReversalRepository reversals;
    @Mock UserRepository users;
    @Mock AuditService audit;
    @InjectMocks SupplierBillService service;

    private UserEntity actor;
    private PurchaseOrder order;
    private SupplierBill bill;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        actor = new UserEntity("Finance operator", "finance@example.test", "hash", Role.MANAGER);
        Supplier supplier = new Supplier("Supplier", "Contact", null, null, null, null);
        set(supplier, "id", 8L);
        order = new PurchaseOrder("PO-FIN-1", supplier, actor, null, null);
        set(order, "id", 4L);
        set(order, "status", PurchaseStatus.RECEIVED);
        bill = new SupplierBill(supplier, order, actor, "SUP-INV-1", LocalDate.now(),
                LocalDate.now().plusDays(30), new BigDecimal("100.00"));
        set(bill, "id", 12L);
    }

    @Test
    void recordsBillOnlyForReceivedOrderAndKeepsSupplierInvoiceAmount() {
        when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order));
        when(bills.existsByPurchaseOrder_Id(4L)).thenReturn(false);
        when(bills.existsBySupplier_IdAndSupplierInvoiceNumberIgnoreCase(8L, "SUP-INV-1")).thenReturn(false);
        when(users.findByEmailIgnoreCase(actor.getEmail())).thenReturn(Optional.of(actor));
        when(bills.save(any(SupplierBill.class))).thenAnswer(call -> call.getArgument(0));

        SupplierBillService.SupplierBillResponse response = service.create(
                new SupplierBillService.CreateBillRequest(4L, "SUP-INV-1", LocalDate.now(),
                        LocalDate.now().plusDays(30), new BigDecimal("100.00")), actor.getEmail());

        assertEquals(new BigDecimal("100.00"), response.amount());
        assertEquals("OPEN", response.status());
    }

    @Test
    void rejectsDuplicateBillForPurchaseOrder() {
        when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order));
        when(bills.existsByPurchaseOrder_Id(4L)).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.create(
                new SupplierBillService.CreateBillRequest(4L, "SUP-INV-2", LocalDate.now(), null,
                        new BigDecimal("100.00")), actor.getEmail()));

        verify(bills, never()).save(any(SupplierBill.class));
    }

    @Test
    void rejectsSupplierPaymentThatExceedsBillBalance() {
        when(bills.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(payments.existsByIdempotencyKey("00000000-0000-0000-0000-000000000011")).thenReturn(false);
        when(payments.sumActiveByBillId(12L)).thenReturn(BigDecimal.ZERO);

        assertThrows(IllegalArgumentException.class, () -> service.recordPayment(12L,
                new InvoiceService.PaymentRequest(new BigDecimal("100.01"), PaymentMethod.CASH, null,
                        "00000000-0000-0000-0000-000000000011", null), actor.getEmail()));

        verify(payments, never()).save(any(SupplierPayment.class));
    }

    private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
