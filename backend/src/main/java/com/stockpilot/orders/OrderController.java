package com.stockpilot.orders;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/api/v1")
public class OrderController {
    private final OrderService orders;
    public OrderController(OrderService orders) { this.orders = orders; }

    @GetMapping("/purchase-orders")
    @PreAuthorize("@rbac.canManagePurchaseOrders(authentication)")
    Page<OrderService.PurchaseResponse> purchases(@RequestParam(required = false) String search,
            @RequestParam(required = false) PurchaseStatus status, Pageable pageable) {
        return orders.purchases(search, status, pageable);
    }

    @GetMapping("/receiving-orders")
    @PreAuthorize("@rbac.canReceivePurchaseOrders(authentication)")
    Page<OrderService.ReceivingResponse> receivingOrders(Pageable pageable) { return orders.receivingOrders(pageable); }

    @GetMapping("/purchase-orders/{id}")
    @PreAuthorize("@rbac.canManagePurchaseOrders(authentication)")
    OrderService.PurchaseResponse purchase(@PathVariable Long id) { return orders.purchase(id); }

    @PostMapping("/purchase-orders")
    @PreAuthorize("@rbac.canManagePurchaseOrders(authentication)")
    OrderService.PurchaseResponse createPurchase(@Valid @RequestBody OrderService.PurchaseRequest request, Authentication auth) {
        return orders.createPurchase(request, auth.getName());
    }

    @PostMapping("/purchase-orders/{id}/submit")
    @PreAuthorize("@rbac.canManagePurchaseOrders(authentication)")
    OrderService.PurchaseResponse submitPurchase(@PathVariable Long id, Authentication auth) {
        return orders.submitPurchase(id, auth.getName());
    }

    @PutMapping("/purchase-orders/{id}")
    @PreAuthorize("@rbac.canManagePurchaseOrders(authentication)")
    OrderService.PurchaseResponse editPurchase(@PathVariable Long id, @Valid @RequestBody OrderService.PurchaseRequest request, Authentication auth) {
        return orders.editPurchase(id, request, auth.getName());
    }

    @PostMapping("/purchase-orders/{id}/approve")
    @PreAuthorize("@rbac.canApprovePurchaseOrders(authentication)")
    OrderService.PurchaseResponse approvePurchase(@PathVariable Long id, Authentication auth) {
        return orders.approvePurchase(id, auth.getName());
    }

    @PostMapping("/purchase-orders/{id}/cancel")
    @PreAuthorize("@rbac.canManagePurchaseOrders(authentication)")
    OrderService.PurchaseResponse cancelPurchase(@PathVariable Long id, Authentication auth) {
        return orders.cancelPurchase(id, auth.getName());
    }

    @PostMapping("/purchase-orders/{id}/receipts")
    @PreAuthorize("@rbac.canReceivePurchaseOrders(authentication)")
    OrderService.ReceivingResponse receive(@PathVariable Long id, @Valid @RequestBody OrderService.ReceiptRequest request, Authentication auth) {
        return orders.receive(id, request, auth.getName());
    }

    @GetMapping("/purchase-orders/{id}/receipts")
    @PreAuthorize("@rbac.canReceivePurchaseOrders(authentication)")
    java.util.List<OrderService.ReceiptResponse> receiptHistory(@PathVariable Long id) { return orders.receiptHistory(id); }

    @PostMapping("/purchase-orders/{id}/returns")
    @PreAuthorize("@rbac.canReceivePurchaseOrders(authentication)")
    OrderService.SupplierReturnResponse returnGoods(@PathVariable Long id, @Valid @RequestBody OrderService.ReturnRequest request, Authentication auth) {
        return orders.returnGoods(id, request, auth.getName());
    }

    @GetMapping("/purchase-orders/{id}/returns")
    @PreAuthorize("@rbac.canReceivePurchaseOrders(authentication)")
    java.util.List<OrderService.SupplierReturnResponse> returnHistory(@PathVariable Long id) { return orders.returnHistory(id); }

    @GetMapping("/supplier-returns")
    @PreAuthorize("@rbac.canReceivePurchaseOrders(authentication)")
    Page<OrderService.SupplierReturnResponse> allReturns(Pageable pageable) { return orders.allReturns(pageable); }

    @GetMapping("/sales-orders")
    @PreAuthorize("@rbac.canManageSalesOrders(authentication)")
    Page<OrderService.SalesResponse> sales(@RequestParam(required = false) String search,
            @RequestParam(required = false) SalesStatus status, Pageable pageable) {
        return orders.sales(pageable, search, status);
    }

    @GetMapping("/fulfillment-orders")
    @PreAuthorize("@rbac.canFulfillSalesOrders(authentication)")
    Page<OrderService.FulfillmentOrderResponse> fulfillmentQueue(Pageable pageable) { return orders.fulfillmentQueue(pageable); }

    @GetMapping("/sales-orders/{id}")
    @PreAuthorize("@rbac.canManageSalesOrders(authentication)")
    OrderService.SalesResponse sale(@PathVariable Long id) { return orders.sale(id); }

    @PostMapping("/sales-orders")
    @PreAuthorize("@rbac.canManageSalesOrders(authentication)")
    OrderService.SalesResponse createSales(@Valid @RequestBody OrderService.SalesRequest request, Authentication auth) {
        return orders.createSales(request, auth.getName());
    }

    @PutMapping("/sales-orders/{id}")
    @PreAuthorize("@rbac.canManageSalesOrders(authentication)")
    OrderService.SalesResponse editSales(@PathVariable Long id, @Valid @RequestBody OrderService.SalesRequest request, Authentication auth) {
        return orders.editSales(id, request, auth.getName());
    }

    @PostMapping("/sales-orders/{id}/submit")
    @PreAuthorize("@rbac.canManageSalesOrders(authentication)")
    OrderService.SalesResponse submitSales(@PathVariable Long id, Authentication auth) {
        return orders.submitSales(id, auth.getName());
    }

    @PostMapping("/sales-orders/{id}/confirm")
    @PreAuthorize("@rbac.canApproveSalesOrders(authentication)")
    OrderService.SalesResponse confirm(@PathVariable Long id, Authentication auth) { return orders.confirm(id, auth.getName()); }

    @PostMapping("/sales-orders/{id}/process")
    @PreAuthorize("@rbac.canFulfillSalesOrders(authentication)")
    OrderService.FulfillmentOrderResponse process(@PathVariable Long id, Authentication auth) {
        return orders.startSalesProcessing(id, auth.getName());
    }

    @PostMapping("/sales-orders/{id}/fulfill")
    @PreAuthorize("@rbac.canFulfillSalesOrders(authentication)")
    OrderService.FulfillmentOrderResponse fulfill(@PathVariable Long id,
                                       @Valid @RequestBody(required = false) OrderService.FulfillmentRequest request,
                                       Authentication auth) {
        return orders.fulfill(id, request, auth.getName());
    }

    @PostMapping("/sales-orders/{id}/cancel")
    @PreAuthorize("@rbac.canManageSalesOrders(authentication)")
    OrderService.SalesResponse cancel(@PathVariable Long id, Authentication auth) { return orders.cancel(id, auth.getName()); }

    @PostMapping("/sales-orders/{id}/returns")
    @PreAuthorize("@rbac.canManageSalesOrders(authentication)")
    OrderService.CustomerReturnResponse returnSales(@PathVariable Long id,
            @Valid @RequestBody OrderService.SalesReturnRequest request, Authentication auth) {
        return orders.returnSales(id, request, auth.getName());
    }

    @GetMapping("/sales-orders/{id}/history")
    @PreAuthorize("@rbac.canManageSalesOrders(authentication)")
    java.util.List<OrderService.SalesHistoryResponse> salesHistory(@PathVariable Long id) { return orders.salesHistory(id); }

    @GetMapping("/sales-orders/{id}/fulfillments")
    @PreAuthorize("@rbac.canManageSalesOrders(authentication)")
    java.util.List<OrderService.FulfillmentResponse> fulfillmentHistory(@PathVariable Long id) { return orders.fulfillmentHistory(id); }

    @GetMapping("/sales-orders/{id}/returns")
    @PreAuthorize("@rbac.canManageSalesOrders(authentication)")
    java.util.List<OrderService.CustomerReturnResponse> customerReturnHistory(@PathVariable Long id) { return orders.customerReturnHistory(id); }
}
