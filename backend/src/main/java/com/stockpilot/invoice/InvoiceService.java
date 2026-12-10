package com.stockpilot.invoice;

import com.stockpilot.audit.AuditService;
import com.stockpilot.orders.SalesOrder;
import com.stockpilot.orders.SalesOrderRepository;
import com.stockpilot.orders.SalesStatus;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import jakarta.transaction.Transactional;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class InvoiceService {
    private final InvoiceRepository invoices;
    private final SalesOrderRepository orders;
    private final InvoicePaymentRepository payments;
    private final InvoicePaymentReversalRepository reversals;
    private final UserRepository users;
    private final AuditService audit;

    public InvoiceService(InvoiceRepository invoices, SalesOrderRepository orders, InvoicePaymentRepository payments,
                          InvoicePaymentReversalRepository reversals, UserRepository users, AuditService audit) {
        this.invoices = invoices;
        this.orders = orders;
        this.payments = payments;
        this.reversals = reversals;
        this.users = users;
        this.audit = audit;
    }

    @Transactional
    public InvoiceResponse create(Long orderId, String email) {
        SalesOrder order = orders.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found."));
        if (order.getStatus() != SalesStatus.FULFILLED) {
            throw new IllegalStateException("Invoices can only be created for fulfilled sales orders.");
        }
        if (invoices.existsBySalesOrderId(orderId)) {
            throw new IllegalStateException("An invoice already exists for this sales order.");
        }
        Invoice invoice = invoices.save(new Invoice(invoiceNumber(), order));
        audit.record(actor(email), "INVOICE_DRAFT_CREATED", "Invoice", invoice.getId(),
                "Draft invoice created for fulfilled sales order " + order.getOrderNumber() + ".");
        return details(invoice, BigDecimal.ZERO);
    }

    @Transactional
    public InvoiceResponse issue(Long id, LocalDate dueDate, String email) {
        Invoice invoice = invoiceForUpdate(id);
        invoice.issue(dueDate);
        audit.record(actor(email), "INVOICE_ISSUED", "Invoice", id, "Invoice issued.");
        return details(invoice, activePaid(invoice.getId()));
    }

    @Transactional
    public InvoiceResponse cancel(Long id, String email) {
        Invoice invoice = invoiceForUpdate(id);
        invoice.cancel(activePaid(invoice.getId()));
        audit.record(actor(email), "INVOICE_CANCELLED", "Invoice", id, "Unpaid invoice cancelled.");
        return details(invoice, activePaid(invoice.getId()));
    }

    @Transactional
    public Page<InvoiceListItem> findAll(String statusFilter, String search, Pageable pageable) {
        InvoiceStatus status = statusFilter == null || statusFilter.isBlank() ? null
                : InvoiceStatus.valueOf(statusFilter.trim().toUpperCase(java.util.Locale.ROOT));
        Page<Invoice> page = invoices.search(status, search == null || search.isBlank() ? null : search.trim(), pageable);
        List<Long> ids = page.getContent().stream().map(Invoice::getId).toList();
        Map<Long, BigDecimal> paidByInvoice = new HashMap<>();
        if (!ids.isEmpty()) {
            payments.sumActiveGroupedByInvoiceIds(ids).forEach(row ->
                    paidByInvoice.put((Long) row[0], ((BigDecimal) row[1]).setScale(2, RoundingMode.HALF_UP)));
        }
        return page.map(invoice -> {
            BigDecimal paid = paidByInvoice.getOrDefault(invoice.getId(), BigDecimal.ZERO.setScale(2));
            invoice.updatePaymentStatus(paid, LocalDate.now());
            return listItem(invoice, paid);
        });
    }

    @Transactional
    public InvoiceResponse findById(Long id) {
        Invoice invoice = invoices.findByIdWithOrder(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."));
        BigDecimal paid = activePaid(id);
        invoice.updatePaymentStatus(paid, LocalDate.now());
        return details(invoice, paid);
    }

    @Transactional
    public PaymentResponse recordPayment(Long invoiceId, PaymentRequest request, String email) {
        Invoice invoice = invoiceForUpdate(invoiceId);
        if (invoice.getStatus() == InvoiceStatus.DRAFT || invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new IllegalStateException("Payments can only be recorded for issued invoices.");
        }
        validatePayment(request);
        if (payments.existsByIdempotencyKey(request.idempotencyKey())) {
            throw new IllegalStateException("This payment request has already been recorded.");
        }
        String reference = normalizeReference(request.reference());
        if (reference != null && payments.existsByInvoice_IdAndTransactionReferenceIgnoreCase(invoiceId, reference)) {
            throw new IllegalStateException("This transaction reference is already recorded for the invoice.");
        }
        BigDecimal paid = activePaid(invoiceId);
        BigDecimal balance = invoice.getTotal().subtract(paid);
        if (request.amount().compareTo(balance) > 0) {
            throw new IllegalArgumentException("Payment amount exceeds the invoice's outstanding balance.");
        }
        Instant paidAt = request.paidAt() == null ? Instant.now() : request.paidAt();
        if (paidAt.isAfter(Instant.now())) throw new IllegalArgumentException("Payment date cannot be in the future.");
        InvoicePayment payment = payments.save(new InvoicePayment(invoice, actor(email), request.amount(),
                request.method(), reference, request.idempotencyKey(), paidAt));
        invoice.updatePaymentStatus(paid.add(payment.getAmount()), LocalDate.now());
        audit.record(actor(email), "INVOICE_PAYMENT_RECORDED", "InvoicePayment", payment.getId(),
                "Payment recorded against invoice " + invoice.getInvoiceNumber() + ".");
        return PaymentResponse.from(payment);
    }

    @Transactional
    public InvoiceResponse reversePayment(Long invoiceId, Long paymentId, String reason, String email) {
        Invoice invoice = invoiceForUpdate(invoiceId);
        if (reason == null || reason.isBlank() || reason.trim().length() > 500) {
            throw new IllegalArgumentException("A reversal reason of at most 500 characters is required.");
        }
        InvoicePayment payment = payments.findByIdAndInvoice_Id(paymentId, invoiceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice payment not found."));
        if (reversals.existsByPayment_Id(paymentId)) {
            throw new IllegalStateException("This payment has already been reversed.");
        }
        reversals.save(new InvoicePaymentReversal(payment, actor(email), reason.trim()));
        BigDecimal remainingPaid = activePaid(invoiceId);
        invoice.updatePaymentStatus(remainingPaid, LocalDate.now());
        audit.record(actor(email), "INVOICE_PAYMENT_REVERSED", "InvoicePayment", paymentId,
                "Payment reversal recorded for invoice " + invoice.getInvoiceNumber() + ": " + reason.trim());
        return details(invoice, remainingPaid);
    }

    @Transactional
    public InvoiceResponse findByIdWithPayments(Long id) {
        return findById(id);
    }

    @Transactional
    public Download download(Long id) {
        Invoice invoice = invoices.findByIdWithOrder(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."));
        BigDecimal paid = activePaid(id);
        invoice.updatePaymentStatus(paid, LocalDate.now());
        List<InvoicePayment> invoicePayments = payments.findByInvoice_IdOrderByPaidAtDesc(id);
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                text(stream, 52, 740, 22, "STOCKPILOT");
                text(stream, 52, 710, 18, invoice.getStatus() == InvoiceStatus.DRAFT ? "DRAFT INVOICE" : "INVOICE");
                text(stream, 52, 674, 11, "Invoice: " + invoice.getInvoiceNumber());
                text(stream, 52, 657, 11, "Order: " + invoice.getSalesOrder().getOrderNumber());
                text(stream, 52, 640, 11, "Issued: " + (invoice.getIssuedAt() == null ? "Not issued" :
                        DateTimeFormatter.ISO_LOCAL_DATE.withZone(java.time.ZoneOffset.UTC).format(invoice.getIssuedAt())));
                text(stream, 52, 623, 11, "Due: " + (invoice.getDueDate() == null ? "Not set" : invoice.getDueDate()));
                text(stream, 52, 594, 11, "Bill to: " + invoice.getSalesOrder().getCustomer().getName());
                text(stream, 52, 577, 10, "Address: " + invoice.getBillingAddress());
                text(stream, 52, 542, 10, "ITEM");
                text(stream, 330, 542, 10, "QTY");
                text(stream, 385, 542, 10, "UNIT PRICE");
                text(stream, 490, 542, 10, "TOTAL");
                int y = 520;
                for (InvoiceItem item : invoice.getItems()) {
                    text(stream, 52, y, 10, item.getProductName());
                    text(stream, 330, y, 10, String.valueOf(item.getQuantity()));
                    text(stream, 385, y, 10, "$" + item.getUnitPrice().toPlainString());
                    text(stream, 490, y, 10, "$" + item.getLineTotal().toPlainString());
                    y -= 18;
                }
                y -= 8;
                text(stream, 385, y, 10, "Subtotal");
                text(stream, 490, y, 10, "$" + invoice.getSubtotal().toPlainString());
                y -= 17;
                text(stream, 385, y, 10, "Discount");
                text(stream, 490, y, 10, "$" + invoice.getDiscountAmount().toPlainString());
                y -= 17;
                text(stream, 385, y, 10, "Tax");
                text(stream, 490, y, 10, "$" + invoice.getTaxAmount().toPlainString());
                y -= 20;
                text(stream, 385, y, 12, "TOTAL");
                text(stream, 490, y, 12, "$" + invoice.getTotal().toPlainString());
                y -= 20;
                text(stream, 385, y, 10, "Paid");
                text(stream, 490, y, 10, "$" + paid.toPlainString());
                y -= 17;
                text(stream, 385, y, 10, "Balance");
                text(stream, 490, y, 10, "$" + invoice.getTotal().subtract(paid).toPlainString());
                if (!invoicePayments.isEmpty()) {
                    y -= 32;
                    text(stream, 52, y, 10, "PAYMENT HISTORY");
                    y -= 17;
                    for (InvoicePayment payment : invoicePayments) {
                        String reversed = payment.isReversed() ? " (REVERSED)" : "";
                        text(stream, 52, y, 9, payment.getPaidAt() + "  " + payment.getMethod() + reversed);
                        text(stream, 490, y, 9, "$" + payment.getAmount().toPlainString());
                        y -= 15;
                    }
                }
            }
            document.save(bytes);
            return new Download(invoice.getInvoiceNumber() + ".pdf", bytes.toByteArray());
        } catch (IOException exception) {
            throw new IllegalStateException("Invoice PDF could not be generated.", exception);
        }
    }

    private Invoice invoiceForUpdate(Long id) {
        return invoices.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."));
    }

    private BigDecimal activePaid(Long invoiceId) {
        return payments.sumActiveByInvoiceId(invoiceId).setScale(2, RoundingMode.HALF_UP);
    }

    private UserEntity actor(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user no longer exists."));
    }

    private void validatePayment(PaymentRequest request) {
        if (request == null || request.amount() == null || request.amount().signum() <= 0
                || request.amount().scale() > 2 || request.amount().precision() - request.amount().scale() > 10) {
            throw new IllegalArgumentException("Payment amount must be positive and within the supported currency range.");
        }
        if (request.method() == null) throw new IllegalArgumentException("Payment method is required.");
        try {
            UUID.fromString(request.idempotencyKey());
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("A valid payment idempotency key is required.");
        }
    }

    private String normalizeReference(String reference) {
        if (reference == null || reference.isBlank()) return null;
        String value = reference.trim();
        if (value.length() > 120) throw new IllegalArgumentException("Transaction reference cannot exceed 120 characters.");
        return value;
    }

    private InvoiceListItem listItem(Invoice invoice, BigDecimal paid) {
        return new InvoiceListItem(invoice.getId(), invoice.getInvoiceNumber(), invoice.getSalesOrder().getId(),
                invoice.getSalesOrder().getOrderNumber(), invoice.getSalesOrder().getCustomer().getName(),
                invoice.getIssuedAt(), invoice.getDueDate(), invoice.getStatus(), invoice.getSubtotal(),
                invoice.getDiscountAmount(), invoice.getTaxAmount(), invoice.getTotal(), paid,
                invoice.getTotal().subtract(paid));
    }

    private InvoiceResponse details(Invoice invoice, BigDecimal paid) {
        List<InvoiceLine> lines = invoice.getItems().stream().map(item -> new InvoiceLine(item.getId(),
                item.getProductName(), item.getProductDescription(), item.getQuantity(), item.getUnitPrice(),
                item.getLineTotal())).toList();
        List<PaymentResponse> paymentLines = payments.findByInvoice_IdOrderByPaidAtDesc(invoice.getId()).stream()
                .map(PaymentResponse::from).toList();
        return new InvoiceResponse(invoice.getId(), invoice.getInvoiceNumber(), invoice.getSalesOrder().getId(),
                invoice.getSalesOrder().getOrderNumber(), invoice.getSalesOrder().getCustomer().getName(),
                invoice.getSalesOrder().getCustomer().getEmail(), invoice.getIssuedAt(), invoice.getDueDate(),
                invoice.getStatus(), invoice.getBillingAddress(), invoice.getSubtotal(), invoice.getDiscountAmount(),
                invoice.getTaxAmount(), invoice.getTotal(), paid, invoice.getTotal().subtract(paid), lines, paymentLines);
    }

    private String invoiceNumber() {
        return "INV-" + UUID.randomUUID().toString().toUpperCase(java.util.Locale.ROOT);
    }

    private void text(PDPageContentStream stream, float x, float y, int size, String value) throws IOException {
        stream.beginText();
        stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), size);
        stream.newLineAtOffset(x, y);
        stream.showText(safe(value));
        stream.endText();
    }

    private String safe(String value) {
        return value == null ? "" : value.replaceAll("[^\\x20-\\x7E]", "?");
    }

    public record PaymentRequest(BigDecimal amount, PaymentMethod method, String reference, String idempotencyKey,
                                 Instant paidAt) {}
    public record ReversalRequest(
            @jakarta.validation.constraints.NotBlank
            @jakarta.validation.constraints.Size(max = 500) String reason) {}
    public record Download(String filename, byte[] bytes) {}
    public record InvoiceListItem(Long id, String invoiceNumber, Long orderId, String orderNumber, String customerName,
                                  Instant issuedAt, LocalDate dueDate, InvoiceStatus status, BigDecimal subtotal,
                                  BigDecimal discountAmount, BigDecimal taxAmount, BigDecimal total,
                                  BigDecimal amountPaid, BigDecimal balance) {}
    public record InvoiceLine(Long id, String productName, String productDescription, int quantity,
                              BigDecimal unitPrice, BigDecimal lineTotal) {}
    public record PaymentResponse(Long id, BigDecimal amount, PaymentMethod method, String reference, Instant paidAt,
                                  boolean reversed, String recordedBy) {
        static PaymentResponse from(InvoicePayment payment) {
            return new PaymentResponse(payment.getId(), payment.getAmount(), payment.getMethod(),
                    payment.getTransactionReference(), payment.getPaidAt(), payment.isReversed(),
                    payment.getRecordedBy().getName());
        }
    }
    public record InvoiceResponse(Long id, String invoiceNumber, Long orderId, String orderNumber, String customerName,
                                  String customerEmail, Instant issuedAt, LocalDate dueDate, InvoiceStatus status,
                                  String billingAddress, BigDecimal subtotal, BigDecimal discountAmount,
                                  BigDecimal taxAmount, BigDecimal total, BigDecimal amountPaid, BigDecimal balance,
                                  List<InvoiceLine> items, List<PaymentResponse> payments) {}
}
