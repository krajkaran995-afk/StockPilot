package com.stockpilot.invoice;

import com.stockpilot.audit.AuditService;
import com.stockpilot.contact.Supplier;
import com.stockpilot.orders.PurchaseOrder;
import com.stockpilot.orders.PurchaseOrderRepository;
import com.stockpilot.orders.PurchaseStatus;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SupplierBillService {
    private final SupplierBillRepository bills;
    private final PurchaseOrderRepository orders;
    private final SupplierPaymentRepository payments;
    private final SupplierPaymentReversalRepository reversals;
    private final UserRepository users;
    private final AuditService audit;

    public SupplierBillService(SupplierBillRepository bills, PurchaseOrderRepository orders,
                               SupplierPaymentRepository payments, SupplierPaymentReversalRepository reversals,
                               UserRepository users, AuditService audit) {
        this.bills = bills;
        this.orders = orders;
        this.payments = payments;
        this.reversals = reversals;
        this.users = users;
        this.audit = audit;
    }

    @Transactional
    public SupplierBillResponse create(CreateBillRequest request, String email) {
        if (request == null || request.purchaseOrderId() == null || request.purchaseOrderId() <= 0
                || request.supplierInvoiceNumber() == null || request.supplierInvoiceNumber().isBlank()
                || request.supplierInvoiceNumber().trim().length() > 120 || request.issuedDate() == null
                || request.amount() == null || request.amount().signum() <= 0 || request.amount().scale() > 2
                || request.amount().precision() - request.amount().scale() > 10) {
            throw new IllegalArgumentException("Supplier invoice number, issue date, and a valid positive amount are required.");
        }
        PurchaseOrder order = orders.findByIdForUpdate(request.purchaseOrderId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found."));
        if (order.getStatus() != PurchaseStatus.RECEIVED) {
            throw new IllegalStateException("Supplier bills can only be recorded for fully received purchase orders.");
        }
        if (bills.existsByPurchaseOrder_Id(order.getId())) {
            throw new IllegalStateException("A supplier bill already exists for this purchase order.");
        }
        String number = request.supplierInvoiceNumber().trim();
        Supplier supplier = order.getSupplier();
        if (bills.existsBySupplier_IdAndSupplierInvoiceNumberIgnoreCase(supplier.getId(), number)) {
            throw new IllegalStateException("This supplier invoice number is already recorded.");
        }
        if (request.dueDate() != null && request.dueDate().isBefore(request.issuedDate())) {
            throw new IllegalArgumentException("Supplier bill due date cannot be before its issue date.");
        }
        SupplierBill bill = bills.save(new SupplierBill(supplier, order, actor(email), number, request.issuedDate(),
                request.dueDate(), request.amount()));
        audit.record(actor(email), "SUPPLIER_BILL_RECORDED", "SupplierBill", bill.getId(),
                "Supplier invoice recorded for purchase order " + order.getOrderNumber() + ".");
        return response(bill, BigDecimal.ZERO.setScale(2), List.of());
    }

    @Transactional
    public Page<SupplierBillResponse> list(String search, Pageable pageable) {
        Page<SupplierBill> page = bills.search(search == null || search.isBlank() ? null : search.trim(), pageable);
        Map<Long, BigDecimal> paidByBill = new HashMap<>();
        List<Long> ids = page.getContent().stream().map(SupplierBill::getId).toList();
        if (!ids.isEmpty()) {
            payments.sumActiveGroupedByBillIds(ids).forEach(row ->
                    paidByBill.put((Long) row[0], ((BigDecimal) row[1]).setScale(2, RoundingMode.HALF_UP)));
        }
        return page.map(bill -> response(bill,
                paidByBill.getOrDefault(bill.getId(), BigDecimal.ZERO.setScale(2)), List.of()));
    }

    @Transactional
    public SupplierBillResponse get(Long billId) {
        SupplierBill bill = bill(billId);
        BigDecimal paid = activePaid(billId);
        return response(bill, paid, payments.findByBill_IdOrderByPaidAtDesc(billId).stream()
                .map(SupplierPaymentResponse::from).toList());
    }

    @Transactional
    public SupplierPaymentResponse recordPayment(Long billId, InvoiceService.PaymentRequest request, String email) {
        SupplierBill bill = billForUpdate(billId);
        validatePayment(request);
        if (payments.existsByIdempotencyKey(request.idempotencyKey())) {
            throw new IllegalStateException("This supplier payment request has already been recorded.");
        }
        String reference = request.reference() == null || request.reference().isBlank() ? null : request.reference().trim();
        if (reference != null && (reference.length() > 120 || payments.existsByBill_IdAndTransactionReferenceIgnoreCase(billId, reference))) {
            throw new IllegalStateException("This supplier payment reference is invalid or already recorded.");
        }
        BigDecimal paid = activePaid(billId);
        if (request.amount().compareTo(bill.getAmount().subtract(paid)) > 0) {
            throw new IllegalArgumentException("Payment amount exceeds the supplier bill's outstanding balance.");
        }
        Instant paidAt = request.paidAt() == null ? Instant.now() : request.paidAt();
        if (paidAt.isAfter(Instant.now())) throw new IllegalArgumentException("Payment date cannot be in the future.");
        SupplierPayment payment = payments.save(new SupplierPayment(bill, actor(email), request.amount(),
                request.method(), reference, request.idempotencyKey(), paidAt));
        audit.record(actor(email), "SUPPLIER_PAYMENT_RECORDED", "SupplierPayment", payment.getId(),
                "Supplier payment recorded for bill " + bill.getSupplierInvoiceNumber() + ".");
        return SupplierPaymentResponse.from(payment);
    }

    @Transactional
    public SupplierBillResponse reversePayment(Long billId, Long paymentId, String reason, String email) {
        SupplierBill bill = billForUpdate(billId);
        if (reason == null || reason.isBlank() || reason.trim().length() > 500) {
            throw new IllegalArgumentException("A reversal reason of at most 500 characters is required.");
        }
        SupplierPayment payment = payments.findByIdAndBill_Id(paymentId, billId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier payment not found."));
        if (reversals.existsByPayment_Id(paymentId)) {
            throw new IllegalStateException("This supplier payment has already been reversed.");
        }
        reversals.save(new SupplierPaymentReversal(payment, actor(email), reason.trim()));
        audit.record(actor(email), "SUPPLIER_PAYMENT_REVERSED", "SupplierPayment", paymentId,
                "Supplier payment reversal recorded for bill " + bill.getSupplierInvoiceNumber() + ".");
        return get(billId);
    }

    private SupplierBill bill(Long id) {
        return bills.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier bill not found."));
    }

    private SupplierBill billForUpdate(Long id) {
        return bills.findByIdForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier bill not found."));
    }

    private BigDecimal activePaid(Long id) {
        return payments.sumActiveByBillId(id).setScale(2, RoundingMode.HALF_UP);
    }

    private UserEntity actor(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user no longer exists."));
    }

    private void validatePayment(InvoiceService.PaymentRequest request) {
        if (request == null || request.amount() == null || request.amount().signum() <= 0
                || request.amount().scale() > 2 || request.amount().precision() - request.amount().scale() > 10
                || request.method() == null) {
            throw new IllegalArgumentException("A valid positive payment amount and method are required.");
        }
        try {
            UUID.fromString(request.idempotencyKey());
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("A valid payment idempotency key is required.");
        }
    }

    private SupplierBillResponse response(SupplierBill bill, BigDecimal paid, List<SupplierPaymentResponse> history) {
        BigDecimal balance = bill.getAmount().subtract(paid);
        String status = balance.signum() == 0 ? "PAID"
                : bill.getDueDate() != null && bill.getDueDate().isBefore(LocalDate.now()) ? "OVERDUE"
                : paid.signum() > 0 ? "PARTIALLY_PAID" : "OPEN";
        return new SupplierBillResponse(bill.getId(), bill.getSupplier().getId(), bill.getSupplier().getName(),
                bill.getPurchaseOrder().getId(), bill.getPurchaseOrder().getOrderNumber(),
                bill.getSupplierInvoiceNumber(), bill.getIssuedDate(), bill.getDueDate(), bill.getAmount(),
                paid, balance, status, history);
    }

    public record CreateBillRequest(Long purchaseOrderId, String supplierInvoiceNumber, LocalDate issuedDate,
                                    LocalDate dueDate, BigDecimal amount) {}
    public record SupplierBillResponse(Long id, Long supplierId, String supplierName, Long purchaseOrderId,
                                       String purchaseOrderNumber, String supplierInvoiceNumber, LocalDate issuedDate,
                                       LocalDate dueDate, BigDecimal amount, BigDecimal amountPaid, BigDecimal balance,
                                       String status, List<SupplierPaymentResponse> payments) {}
    public record SupplierPaymentResponse(Long id, BigDecimal amount, PaymentMethod method, String reference,
                                          Instant paidAt, boolean reversed, String recordedBy) {
        static SupplierPaymentResponse from(SupplierPayment payment) {
            return new SupplierPaymentResponse(payment.getId(), payment.getAmount(), payment.getMethod(),
                    payment.getTransactionReference(), payment.getPaidAt(), payment.isReversed(),
                    payment.getRecordedBy().getName());
        }
    }
}
