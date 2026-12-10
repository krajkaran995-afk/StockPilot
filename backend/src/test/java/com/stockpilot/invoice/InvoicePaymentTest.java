package com.stockpilot.invoice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockpilot.audit.AuditService;
import com.stockpilot.catalog.Category;
import com.stockpilot.catalog.Product;
import com.stockpilot.contact.Customer;
import com.stockpilot.orders.SalesOrder;
import com.stockpilot.orders.SalesOrderItem;
import com.stockpilot.orders.SalesOrderRepository;
import com.stockpilot.security.RbacService;
import com.stockpilot.user.Role;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InvoicePaymentTest {
    @Mock InvoiceRepository invoices;
    @Mock SalesOrderRepository orders;
    @Mock InvoicePaymentRepository payments;
    @Mock InvoicePaymentReversalRepository reversals;
    @Mock UserRepository users;
    @Mock AuditService audit;
    @InjectMocks InvoiceService service;

    private UserEntity actor;
    private SalesOrder order;
    private Invoice invoice;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        actor = new UserEntity("Finance operator", "finance@example.test", "hash", Role.MANAGER);
        Product product = new Product("INV-1", "Invoice item", "Description",
                new Category("Invoice category", null), "each", new BigDecimal("4.00"),
                new BigDecimal("10.00"), 2);
        order = new SalesOrder("SO-INV-1", new Customer("Invoice customer", "buyer@example.test", null,
                "1 Main Street"), actor);
        SalesOrderItem item = new SalesOrderItem(product, 2, new BigDecimal("10.00"));
        order.addItem(item);
        order.confirm();
        item.fulfill(2);
        order.fulfill();
        set(order, "id", 41L);
        invoice = new Invoice("INV-TEST-1", order);
        invoice.issue(LocalDate.now().plusDays(10));
        set(invoice, "id", 81L);
    }

    @Test
    void acceptsPartialPaymentAndUpdatesInvoiceStatus() {
        when(users.findByEmailIgnoreCase(actor.getEmail())).thenReturn(Optional.of(actor));
        when(invoices.findByIdForUpdate(81L)).thenReturn(Optional.of(invoice));
        when(payments.sumActiveByInvoiceId(81L)).thenReturn(BigDecimal.ZERO);
        when(payments.existsByIdempotencyKey("00000000-0000-0000-0000-000000000001")).thenReturn(false);
        when(payments.save(any(InvoicePayment.class))).thenAnswer(call -> call.getArgument(0));

        InvoiceService.PaymentResponse result = service.recordPayment(81L,
                new InvoiceService.PaymentRequest(new BigDecimal("7.50"), PaymentMethod.BANK_TRANSFER, null,
                        "00000000-0000-0000-0000-000000000001", null), actor.getEmail());

        assertEquals(new BigDecimal("7.50"), result.amount());
        assertEquals(InvoiceStatus.PARTIALLY_PAID, invoice.getStatus());
        verify(payments).save(any(InvoicePayment.class));
    }

    @Test
    void rejectsPaymentAboveOutstandingBalance() {
        when(invoices.findByIdForUpdate(81L)).thenReturn(Optional.of(invoice));
        when(payments.sumActiveByInvoiceId(81L)).thenReturn(BigDecimal.ZERO);
        when(payments.existsByIdempotencyKey("00000000-0000-0000-0000-000000000002")).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> service.recordPayment(81L,
                new InvoiceService.PaymentRequest(new BigDecimal("20.01"), PaymentMethod.CASH, null,
                        "00000000-0000-0000-0000-000000000002", null), actor.getEmail()));

        verify(payments, never()).save(any(InvoicePayment.class));
    }

    @Test
    void rejectsRepeatedIdempotencyKey() {
        when(invoices.findByIdForUpdate(81L)).thenReturn(Optional.of(invoice));
        when(payments.existsByIdempotencyKey("00000000-0000-0000-0000-000000000003")).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.recordPayment(81L,
                new InvoiceService.PaymentRequest(new BigDecimal("5.00"), PaymentMethod.CASH, null,
                        "00000000-0000-0000-0000-000000000003", null), actor.getEmail()));

        verify(payments, never()).save(any(InvoicePayment.class));
    }

    private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
