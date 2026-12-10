package com.stockpilot.invoice;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import com.stockpilot.invoice.PaymentMethod;

@RestController
@RequestMapping("/api/v1/invoices")
@PreAuthorize("@rbac.canManageInvoices(authentication)")
public class InvoiceController {
    private final InvoiceService invoices;
    public InvoiceController(InvoiceService invoices) { this.invoices = invoices; }

    @GetMapping
    Page<InvoiceService.InvoiceListItem> find(@RequestParam(required = false) String status,
            @RequestParam(required = false) String search, Pageable pageable) {
        return invoices.findAll(status, search, pageable);
    }

    @GetMapping("/{id}")
    InvoiceService.InvoiceResponse findById(@PathVariable Long id) { return invoices.findById(id); }

    @PostMapping
    InvoiceService.InvoiceResponse create(@RequestParam Long orderId, Authentication auth) {
        return invoices.create(orderId, auth.getName());
    }

    @PostMapping("/{id}/issue")
    InvoiceService.InvoiceResponse issue(@PathVariable Long id, @RequestBody(required = false) IssueRequest request,
                                         Authentication auth) {
        return invoices.issue(id, request == null ? null : request.dueDate(), auth.getName());
    }

    @PostMapping("/{id}/cancel")
    InvoiceService.InvoiceResponse cancel(@PathVariable Long id, Authentication auth) {
        return invoices.cancel(id, auth.getName());
    }

    @PostMapping("/{id}/payments")
    InvoiceService.PaymentResponse recordPayment(@PathVariable Long id,
            @Valid @RequestBody PaymentRequest request, Authentication auth) {
        return invoices.recordPayment(id, request.toServiceRequest(), auth.getName());
    }

    @PostMapping("/{id}/payments/{paymentId}/reverse")
    @PreAuthorize("@rbac.canReversePayments(authentication)")
    InvoiceService.InvoiceResponse reversePayment(@PathVariable Long id, @PathVariable Long paymentId,
            @Valid @RequestBody InvoiceService.ReversalRequest request, Authentication auth) {
        return invoices.reversePayment(id, paymentId, request.reason(), auth.getName());
    }

    @GetMapping("/{id}/pdf")
    ResponseEntity<ByteArrayResource> download(@PathVariable Long id) {
        InvoiceService.Download download = invoices.download(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(download.filename()).build().toString())
                .body(new ByteArrayResource(download.bytes()));
    }

    public record IssueRequest(java.time.LocalDate dueDate) {}
    public record PaymentRequest(
            @jakarta.validation.constraints.NotNull
            @jakarta.validation.constraints.DecimalMin(value = "0.01")
            @jakarta.validation.constraints.Digits(integer = 10, fraction = 2)
            java.math.BigDecimal amount,
            @jakarta.validation.constraints.NotNull PaymentMethod method,
            @jakarta.validation.constraints.Size(max = 120) String reference,
            @jakarta.validation.constraints.NotBlank
            @jakarta.validation.constraints.Pattern(regexp = "^[0-9a-fA-F-]{36}$") String idempotencyKey,
            java.time.Instant paidAt) {
        InvoiceService.PaymentRequest toServiceRequest() {
            return new InvoiceService.PaymentRequest(amount, method, reference, idempotencyKey, paidAt);
        }
    }
}
