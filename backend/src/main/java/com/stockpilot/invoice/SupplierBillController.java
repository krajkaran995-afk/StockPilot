package com.stockpilot.invoice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/supplier-bills")
@PreAuthorize("@rbac.canManagePurchaseOrders(authentication)")
public class SupplierBillController {
    private final SupplierBillService bills;
    public SupplierBillController(SupplierBillService bills) { this.bills = bills; }

    @GetMapping
    Page<SupplierBillService.SupplierBillResponse> list(@RequestParam(required = false) String search,
                                                        Pageable pageable) {
        return bills.list(search, pageable);
    }

    @GetMapping("/{id}")
    SupplierBillService.SupplierBillResponse get(@PathVariable Long id) { return bills.get(id); }

    @PostMapping
    SupplierBillService.SupplierBillResponse create(@Valid @RequestBody SupplierBillService.CreateBillRequest request,
                                                    Authentication auth) {
        return bills.create(request, auth.getName());
    }

    @PostMapping("/{id}/payments")
    SupplierBillService.SupplierPaymentResponse recordPayment(@PathVariable Long id,
            @Valid @RequestBody PaymentRequest request, Authentication auth) {
        return bills.recordPayment(id, request.toServiceRequest(), auth.getName());
    }

    @PostMapping("/{id}/payments/{paymentId}/reverse")
    @PreAuthorize("@rbac.canReversePayments(authentication)")
    SupplierBillService.SupplierBillResponse reverse(@PathVariable Long id, @PathVariable Long paymentId,
            @Valid @RequestBody ReversalRequest request, Authentication auth) {
        return bills.reversePayment(id, paymentId, request.reason(), auth.getName());
    }

    public record PaymentRequest(
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,
            @NotNull PaymentMethod method, @Size(max = 120) String reference,
            @NotBlank @Pattern(regexp = "^[0-9a-fA-F-]{36}$") String idempotencyKey, Instant paidAt) {
        InvoiceService.PaymentRequest toServiceRequest() {
            return new InvoiceService.PaymentRequest(amount, method, reference, idempotencyKey, paidAt);
        }
    }

    public record ReversalRequest(@NotBlank @Size(max = 500) String reason) {}
}
