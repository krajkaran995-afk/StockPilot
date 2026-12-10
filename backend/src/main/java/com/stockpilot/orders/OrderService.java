package com.stockpilot.orders;

import com.stockpilot.catalog.Product;
import com.stockpilot.catalog.ProductRepository;
import com.stockpilot.audit.AuditService;
import com.stockpilot.contact.Customer;
import com.stockpilot.contact.CustomerRepository;
import com.stockpilot.contact.Supplier;
import com.stockpilot.contact.SupplierRepository;
import com.stockpilot.inventory.MovementType;
import com.stockpilot.inventory.StockMovement;
import com.stockpilot.inventory.StockMovementRepository;
import com.stockpilot.notification.NotificationService;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderService {
    private final PurchaseOrderRepository purchases;
    private final SalesOrderRepository sales;
    private final ProductRepository products;
    private final SupplierRepository suppliers;
    private final CustomerRepository customers;
    private final UserRepository users;
    private final StockMovementRepository movements;
    private final NotificationService notifications;
    private final AuditService audit;
    private final PurchaseReceiptRepository receiptHistory;
    private final SupplierReturnRepository returns;
    private final SalesOrderStatusHistoryRepository salesStatusHistory;
    private final SalesFulfillmentRepository salesFulfillments;
    private final CustomerReturnRepository customerReturns;

    public OrderService(PurchaseOrderRepository purchases, SalesOrderRepository sales, ProductRepository products,
                        SupplierRepository suppliers, CustomerRepository customers, UserRepository users,
                        StockMovementRepository movements, NotificationService notifications, AuditService audit,
                        PurchaseReceiptRepository receipts, SupplierReturnRepository returns,
                        SalesOrderStatusHistoryRepository salesStatusHistory,
                        SalesFulfillmentRepository salesFulfillments, CustomerReturnRepository customerReturns) {
        this.purchases = purchases; this.sales = sales; this.products = products; this.suppliers = suppliers;
        this.customers = customers; this.users = users; this.movements = movements;
        this.notifications = notifications; this.audit = audit; this.receiptHistory = receipts; this.returns = returns;
        this.salesStatusHistory = salesStatusHistory; this.salesFulfillments = salesFulfillments;
        this.customerReturns = customerReturns;
    }

    @Transactional
    public PurchaseResponse createPurchase(PurchaseRequest request, String email) {
        Supplier supplier = suppliers.findById(request.supplierId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier not found."));
        if (!supplier.isActive()) throw new IllegalStateException("Inactive suppliers cannot be used for new purchase orders.");
        UserEntity actor = actor(email);
        PurchaseOrder order = new PurchaseOrder(orderNumber("PO"), supplier, actor,
                request.expectedDeliveryDate(), request.notes());
        for (PurchaseLine line : request.items()) {
            Product product = products.findById(line.productId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
            if (!product.isActive()) throw new IllegalStateException("Inactive products cannot be added to a purchase order.");
            order.addItem(new PurchaseOrderItem(product, line.quantity(), line.unitCost()));
        }
        order.replaceDraft(supplier, request.expectedDeliveryDate(), request.notes(),
                order.getItems().stream().map(item -> new PurchaseOrderItem(item.getProduct(), item.getQuantity(), item.getUnitCost())).toList(),
                request.taxAmount(), request.discountAmount());
        PurchaseOrder saved = purchases.save(order);
        audit.record(actor, "PURCHASE_ORDER_CREATED", "PurchaseOrder", saved.getId(), "Draft purchase order created.");
        return PurchaseResponse.from(saved);
    }

    @Transactional
    public PurchaseResponse editPurchase(Long id, PurchaseRequest request, String email) {
        PurchaseOrder order = purchases.findByIdForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found."));
        Supplier supplier = suppliers.findById(request.supplierId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier not found."));
        if (!supplier.isActive()) throw new IllegalStateException("Inactive suppliers cannot be used for new purchase orders.");
        List<PurchaseOrderItem> replacement = request.items().stream().map(line -> {
            Product product = products.findById(line.productId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
            if (!product.isActive()) throw new IllegalStateException("Inactive products cannot be added to a purchase order.");
            return new PurchaseOrderItem(product, line.quantity(), line.unitCost());
        }).toList();
        order.replaceDraft(supplier, request.expectedDeliveryDate(), request.notes(), replacement, request.taxAmount(), request.discountAmount());
        audit.record(actor(email), "PURCHASE_ORDER_EDITED", "PurchaseOrder", id, "Draft purchase order updated.");
        return PurchaseResponse.from(order);
    }

    @Transactional
    public PurchaseResponse approvePurchase(Long id, String email) {
        PurchaseOrder order = purchases.findByIdForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found."));
        UserEntity approver = actor(email); order.approve(approver);
        audit.record(approver, "PURCHASE_ORDER_APPROVED", "PurchaseOrder", id, "Purchase order approved.");
        return PurchaseResponse.from(order);
    }

    @Transactional
    public PurchaseResponse submitPurchase(Long id, String email) {
        PurchaseOrder order = purchases.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found."));
        order.submit();
        audit.record(actor(email), "PURCHASE_ORDER_SUBMITTED", "PurchaseOrder", order.getId(), "Purchase order submitted.");
        return PurchaseResponse.from(order);
    }

    @Transactional
    public PurchaseResponse cancelPurchase(Long id, String email) {
        PurchaseOrder order = purchases.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found."));
        order.cancel();
        audit.record(actor(email), "PURCHASE_ORDER_CANCELLED", "PurchaseOrder", order.getId(), "Purchase order cancelled before receipt.");
        return PurchaseResponse.from(order);
    }

    @Transactional
    public ReceivingResponse receive(Long id, ReceiptRequest request, String email) {
        PurchaseOrder order = purchases.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found."));
        if (order.getStatus() != PurchaseStatus.APPROVED
                && order.getStatus() != PurchaseStatus.PARTIALLY_RECEIVED) {
            throw new IllegalStateException("Only a submitted or partially received purchase order can receive goods.");
        }
        UserEntity actor = actor(email);
        java.util.Map<Long, ReceiptLine> receipts = new java.util.HashMap<>();
        for (ReceiptLine receipt : request.items()) {
            if (receipts.put(receipt.itemId(), receipt) != null) {
                throw new IllegalArgumentException("Receipt items must not contain duplicate lines.");
            }
        }
        List<PurchaseOrderItem> selectedItems = receipts.keySet().stream().map(itemId -> order.getItems().stream()
                .filter(candidate -> candidate.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Receipt item does not belong to this purchase order.")))
                .sorted(Comparator.comparing(item -> item.getProduct().getId())).toList();
        for (PurchaseOrderItem item : selectedItems) {
            ReceiptLine receipt = receipts.get(item.getId());
            Product product = products.findByIdForUpdate(item.getProduct().getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
            item.receive(receipt.quantity());
            product.receive(receipt.quantity());
            receiptHistory.save(new PurchaseReceipt(order, item, product, actor, receipt.quantity()));
            notifications.evaluate(product);
            movements.save(new StockMovement(product, actor, MovementType.RECEIPT, receipt.quantity(),
                    order.getOrderNumber(), "Goods received against purchase order"));
        }
        boolean complete = order.getItems().stream().allMatch(item -> item.getReceivedQuantity() == item.getQuantity());
        order.markReceived(complete);
        audit.record(actor, "PURCHASE_RECEIVED", "PurchaseOrder", order.getId(), "Goods receipt recorded.");
        return receivingResponse(order);
    }

    @Transactional
    public SupplierReturnResponse returnGoods(Long id, ReturnRequest request, String email) {
        PurchaseOrder order = purchases.findByIdForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found."));
        UserEntity actor = actor(email);
        PurchaseOrderItem item = order.getItems().stream().filter(row -> row.getId().equals(request.itemId())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Return item does not belong to this purchase order."));
        if (request.quantity() > item.getReceivedQuantity() - returns.sumQuantityByItemId(item.getId()))
            throw new IllegalArgumentException("Return quantity exceeds the unreturned received quantity.");
        Product product = products.findByIdForUpdate(item.getProduct().getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        product.adjust(-request.quantity());
        SupplierReturn saved = returns.save(new SupplierReturn(order, item, product, actor, request.quantity(), request.reason().trim()));
        notifications.evaluate(product);
        movements.save(new StockMovement(product, actor, MovementType.RETURN, -request.quantity(), order.getOrderNumber(), "Supplier return: " + request.reason().trim()));
        audit.record(actor, "SUPPLIER_RETURN_RECORDED", "PurchaseOrder", id, "Supplier return recorded for " + request.quantity() + " units.");
        return new SupplierReturnResponse(id, item.getId(), product.getId(), product.getName(), request.quantity(), request.reason().trim(), saved.getReturnedAt());
    }

    @Transactional
    public Page<PurchaseResponse> purchases(Pageable pageable) {
        return purchases.findAll(pageable).map(PurchaseResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<PurchaseResponse> purchases(String search, PurchaseStatus status, Pageable pageable) {
        return purchases.search(search == null || search.isBlank() ? null : search.trim(), status, pageable)
                .map(PurchaseResponse::from);
    }

    @Transactional
    public Page<ReceivingResponse> receivingOrders(Pageable pageable) {
        return purchases.findByStatusIn(List.of(PurchaseStatus.APPROVED, PurchaseStatus.PARTIALLY_RECEIVED), pageable).map(this::receivingResponse);
    }

    private ReceivingResponse receivingResponse(PurchaseOrder order) {
        return new ReceivingResponse(order.getId(), order.getOrderNumber(), order.getSupplier().getName(), order.getStatus().name(),
                order.getItems().stream().map(item -> new ReceivingItem(item.getId(), item.getProduct().getId(), item.getProduct().getName(), item.getQuantity(), item.getReceivedQuantity())).toList());
    }

    @Transactional
    public PurchaseResponse purchase(Long id) {
        return PurchaseResponse.from(purchases.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found.")));
    }

    @Transactional
    public List<ReceiptResponse> receiptHistory(Long id) {
        if (!purchases.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found.");
        return receiptHistory.findByOrder_IdOrderByReceivedAtDesc(id).stream().map(r -> new ReceiptResponse(r.getId(), r.getItem().getId(), r.getProduct().getName(), r.getQuantity(), r.getActor().getName(), r.getReceivedAt())).toList();
    }

    @Transactional
    public List<SupplierReturnResponse> returnHistory(Long id) {
        if (!purchases.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found.");
        return returns.findByOrder_IdOrderByReturnedAtDesc(id).stream().map(r -> new SupplierReturnResponse(id, r.getItem().getId(), r.getProduct().getId(), r.getProduct().getName(), r.getQuantity(), r.getReason(), r.getReturnedAt())).toList();
    }

    @Transactional
    public Page<SupplierReturnResponse> allReturns(Pageable pageable) {
        return returns.findAll(pageable).map(r -> new SupplierReturnResponse(r.getOrder().getId(), r.getItem().getId(), r.getProduct().getId(), r.getProduct().getName(), r.getQuantity(), r.getReason(), r.getReturnedAt()));
    }

    @Transactional
    public SalesResponse createSales(SalesRequest request, String email) {
        Customer customer = customers.findById(request.customerId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found."));
        if (!customer.isActive()) throw new IllegalStateException("Inactive customers cannot be used for new sales orders.");
        UserEntity creator = actor(email);
        SalesOrder order = new SalesOrder(orderNumber("SO"), customer, creator);
        java.util.Set<Long> productIds = new java.util.HashSet<>();
        for (SalesLine line : request.items()) {
            if (!productIds.add(line.productId())) throw new IllegalArgumentException("A product may appear only once in a sales order.");
            Product product = products.findById(line.productId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
            if (!product.isActive()) throw new IllegalStateException("Inactive products cannot be added to a sales order.");
            order.addItem(new SalesOrderItem(product, line.quantity(), product.getSellingPrice()));
        }
        order.replaceDraft(customer, order.getItems().stream()
                .map(item -> new SalesOrderItem(item.getProduct(), item.getQuantity(), item.getUnitPrice())).toList(),
                request.taxAmount(), request.discountAmount());
        SalesOrder saved = sales.save(order);
        salesStatusHistory.save(new SalesOrderStatusHistory(saved, creator, null, saved.getStatus().name(), "Sales order created."));
        audit.record(creator, "SALES_ORDER_CREATED", "SalesOrder", saved.getId(), "Draft sales order created.");
        return SalesResponse.from(saved);
    }

    @Transactional
    public SalesResponse editSales(Long id, SalesRequest request, String email) {
        SalesOrder order = sales.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found."));
        Customer customer = customers.findById(request.customerId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found."));
        if (!customer.isActive()) throw new IllegalStateException("Inactive customers cannot be used for new sales orders.");
        java.util.Set<Long> productIds = new java.util.HashSet<>();
        List<SalesOrderItem> items = request.items().stream().map(line -> {
            if (!productIds.add(line.productId())) throw new IllegalArgumentException("A product may appear only once in a sales order.");
            Product product = products.findById(line.productId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
            if (!product.isActive()) throw new IllegalStateException("Inactive products cannot be added to a sales order.");
            return new SalesOrderItem(product, line.quantity(), product.getSellingPrice());
        }).toList();
        order.replaceDraft(customer, items, request.taxAmount(), request.discountAmount());
        audit.record(actor(email), "SALES_ORDER_EDITED", "SalesOrder", id, "Draft sales order updated.");
        return SalesResponse.from(order);
    }

    @Transactional
    public SalesResponse submitSales(Long id, String email) {
        SalesOrder order = sales.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found."));
        String oldStatus = order.getStatus().name();
        order.submit();
        UserEntity actor = actor(email);
        salesStatusHistory.save(new SalesOrderStatusHistory(order, actor, oldStatus, order.getStatus().name(), "Submitted for approval."));
        audit.record(actor, "SALES_ORDER_SUBMITTED", "SalesOrder", id, "Sales order submitted for approval.");
        return SalesResponse.from(order);
    }

    @Transactional
    public SalesResponse confirm(Long id, String email) {
        SalesOrder order = sales.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found."));
        if (order.getStatus() == SalesStatus.CONFIRMED) return SalesResponse.from(order);
        if (order.getStatus() != SalesStatus.DRAFT || order.getItems().isEmpty()) {
            throw new IllegalStateException("Only a non-empty draft sales order can be confirmed.");
        }
        UserEntity actor = actor(email);
        String oldStatus = order.getStatus().name();
        List<SalesOrderItem> sorted = order.getItems().stream().sorted(Comparator.comparing(item -> item.getProduct().getId())).toList();
        for (SalesOrderItem item : sorted) {
            Product product = products.findByIdForUpdate(item.getProduct().getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
            product.reserve(item.getQuantity());
            movements.save(new StockMovement(product, actor, MovementType.RESERVATION, item.getQuantity(),
                    order.getOrderNumber(), "Stock reserved for confirmed sales order"));
        }
        order.confirm();
        salesStatusHistory.save(new SalesOrderStatusHistory(order, actor, oldStatus, order.getStatus().name(), "Stock reserved."));
        audit.record(actor, "SALES_ORDER_CONFIRMED", "SalesOrder", order.getId(), "Stock reserved for sales order.");
        return SalesResponse.from(order);
    }

    @Transactional
    public FulfillmentOrderResponse startSalesProcessing(Long id, String email) {
        SalesOrder order = sales.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found."));
        String oldStatus = order.getStatus().name();
        order.startProcessing();
        UserEntity actor = actor(email);
        salesStatusHistory.save(new SalesOrderStatusHistory(order, actor, oldStatus, order.getStatus().name(), "Fulfillment processing started."));
        audit.record(actor, "SALES_ORDER_PROCESSING", "SalesOrder", id, "Order moved to processing.");
        return fulfillmentResponse(order);
    }

    @Transactional
    public FulfillmentOrderResponse fulfill(Long id, FulfillmentRequest request, String email) {
        SalesOrder order = sales.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found."));
        if (order.getStatus() == SalesStatus.FULFILLED) return fulfillmentResponse(order);
        if (order.getStatus() != SalesStatus.CONFIRMED && order.getStatus() != SalesStatus.PROCESSING
                && order.getStatus() != SalesStatus.PARTIALLY_FULFILLED) {
            throw new IllegalStateException("Only a confirmed sales order can be fulfilled.");
        }
        UserEntity actor = actor(email);
        java.util.Map<Long, Integer> quantities = new java.util.HashMap<>();
        if (request == null) {
            order.getItems().stream().filter(item -> item.getQuantity() > item.getFulfilledQuantity())
                    .forEach(item -> quantities.put(item.getId(), item.getQuantity() - item.getFulfilledQuantity()));
        } else {
            for (FulfillmentLine line : request.items()) {
                if (quantities.put(line.itemId(), line.quantity()) != null) {
                    throw new IllegalArgumentException("Fulfillment items must not contain duplicate lines.");
                }
            }
        }
        List<SalesOrderItem> selected = order.getItems().stream().filter(item -> quantities.containsKey(item.getId()))
                .sorted(Comparator.comparing(item -> item.getProduct().getId())).toList();
        if (selected.size() != quantities.size()) {
            throw new IllegalArgumentException("A fulfillment item does not belong to this sales order.");
        }
        if (selected.isEmpty()) throw new IllegalArgumentException("Provide at least one fulfillment quantity.");
        String oldStatus = order.getStatus().name();
        for (SalesOrderItem item : selected) {
            int quantity = quantities.get(item.getId());
            if (quantity <= 0) throw new IllegalArgumentException("Fulfillment quantities must be positive.");
            Product product = products.findByIdForUpdate(item.getProduct().getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
            item.fulfill(quantity);
            product.fulfill(quantity);
            notifications.evaluate(product);
            salesFulfillments.save(new SalesFulfillment(order, item, product, actor, quantity));
            movements.save(new StockMovement(product, actor, MovementType.SALE, -quantity,
                    order.getOrderNumber(), "Sales order fulfilled"));
        }
        order.recordFulfillment();
        salesStatusHistory.save(new SalesOrderStatusHistory(order, actor, oldStatus, order.getStatus().name(), "Sales order quantities fulfilled."));
        audit.record(actor, "SALES_ORDER_FULFILLED", "SalesOrder", order.getId(), "Fulfilled quantities recorded; reserved stock deducted.");
        return fulfillmentResponse(order);
    }

    @Transactional
    public SalesResponse cancel(Long id, String email) {
        SalesOrder order = sales.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found."));
        if (order.getStatus() == SalesStatus.CANCELLED) return SalesResponse.from(order);
        UserEntity actor = actor(email);
        String oldStatus = order.getStatus().name();
        if (order.getStatus() == SalesStatus.CONFIRMED || order.getStatus() == SalesStatus.PROCESSING
                || order.getStatus() == SalesStatus.PARTIALLY_FULFILLED) {
            for (SalesOrderItem item : order.getItems().stream().filter(row -> row.getQuantity() > row.getFulfilledQuantity())
                    .sorted(Comparator.comparing(row -> row.getProduct().getId())).toList()) {
                Product product = products.findByIdForUpdate(item.getProduct().getId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
                int remaining = item.getQuantity() - item.getFulfilledQuantity();
                product.release(remaining);
                movements.save(new StockMovement(product, actor, MovementType.RELEASE, remaining,
                        order.getOrderNumber(), "Reservation released after sales order cancellation"));
            }
        }
        order.cancel();
        salesStatusHistory.save(new SalesOrderStatusHistory(order, actor, oldStatus, order.getStatus().name(), "Cancelled; remaining reservations released."));
        audit.record(actor, "SALES_ORDER_CANCELLED", "SalesOrder", order.getId(), "Sales order cancelled and reservations released where applicable.");
        return SalesResponse.from(order);
    }

    @Transactional
    public CustomerReturnResponse returnSales(Long id, SalesReturnRequest request, String email) {
        SalesOrder order = sales.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found."));
        UserEntity actor = actor(email);
        SalesOrderItem item = order.getItems().stream().filter(row -> row.getId().equals(request.itemId())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Return item does not belong to this sales order."));
        long returned = customerReturns.sumQuantityByItemId(item.getId());
        if (request.quantity() > item.getFulfilledQuantity() - returned) {
            throw new IllegalArgumentException("Return quantity exceeds the unreturned fulfilled quantity.");
        }
        Product product = products.findByIdForUpdate(item.getProduct().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        CustomerReturnCondition condition = request.condition();
        if (condition == CustomerReturnCondition.SELLABLE) {
            product.receive(request.quantity());
            notifications.evaluate(product);
            movements.save(new StockMovement(product, actor, MovementType.RETURN, request.quantity(),
                    order.getOrderNumber(), "Customer return: " + request.reason().trim()));
        }
        CustomerReturn saved = customerReturns.save(new CustomerReturn(order, item, product, actor,
                request.quantity(), condition, request.reason().trim()));
        audit.record(actor, "CUSTOMER_RETURN_RECORDED", "SalesOrder", id,
                "Customer returned " + request.quantity() + " units (" + condition + ").");
        return new CustomerReturnResponse(saved.getId(), item.getId(), product.getId(), product.getName(),
                request.quantity(), condition.name(), request.reason().trim(), saved.getReturnedAt());
    }

    @Transactional(readOnly = true)
    public List<SalesHistoryResponse> salesHistory(Long id) {
        if (!sales.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found.");
        return salesStatusHistory.findByOrder_IdOrderByChangedAtAsc(id).stream()
                .map(row -> new SalesHistoryResponse(row.getId(), row.getFromStatus(), row.getToStatus(),
                        row.getNotes(), row.getActorName(), row.getChangedAt())).toList();
    }

    @Transactional(readOnly = true)
    public List<FulfillmentResponse> fulfillmentHistory(Long id) {
        if (!sales.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found.");
        return salesFulfillments.findByOrder_IdOrderByFulfilledAtDesc(id).stream()
                .map(row -> new FulfillmentResponse(row.getId(), row.getItem().getId(), row.getProduct().getName(),
                        row.getQuantity(), row.getActor().getName(), row.getFulfilledAt())).toList();
    }

    @Transactional(readOnly = true)
    public List<CustomerReturnResponse> customerReturnHistory(Long id) {
        if (!sales.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found.");
        return customerReturns.findByOrder_IdOrderByReturnedAtDesc(id).stream()
                .map(row -> new CustomerReturnResponse(row.getId(), row.getItem().getId(), row.getProduct().getId(),
                        row.getProduct().getName(), row.getQuantity(), row.getCondition().name(), row.getReason(), row.getReturnedAt())).toList();
    }

    @Transactional(readOnly = true)
    public Page<FulfillmentOrderResponse> fulfillmentQueue(Pageable pageable) {
        return sales.findByStatusIn(List.of(SalesStatus.CONFIRMED, SalesStatus.PROCESSING,
                SalesStatus.PARTIALLY_FULFILLED), pageable).map(this::fulfillmentResponse);
    }

    private FulfillmentOrderResponse fulfillmentResponse(SalesOrder order) {
        return new FulfillmentOrderResponse(order.getId(), order.getOrderNumber(), order.getCustomer().getName(),
                order.getStatus().name(), order.getItems().stream().map(item ->
                new FulfillmentOrderItem(item.getId(), item.getProduct().getName(), item.getProduct().getSku(),
                        item.getQuantity(), item.getFulfilledQuantity())).toList());
    }

    @Transactional
    public Page<SalesResponse> sales(Pageable pageable) { return sales(pageable, null, null); }

    @Transactional(readOnly = true)
    public Page<SalesResponse> sales(Pageable pageable, String search, SalesStatus status) {
        return sales.search(search == null || search.isBlank() ? null : search.trim(), status, pageable)
                .map(SalesResponse::from);
    }

    @Transactional
    public SalesResponse sale(Long id) {
        return SalesResponse.from(sales.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found.")));
    }

    private UserEntity actor(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User session is no longer valid."));
    }

    private String orderNumber(String prefix) {
        return prefix + "-" + LocalDate.now().toString().replace("-", "") + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    public record PurchaseLine(@jakarta.validation.constraints.NotNull Long productId,
                               @jakarta.validation.constraints.Min(1) int quantity,
                               @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.DecimalMin("0.01") @jakarta.validation.constraints.Digits(integer = 10, fraction = 2) BigDecimal unitCost) {}
    public record PurchaseRequest(@jakarta.validation.constraints.NotNull Long supplierId,
                                  LocalDate expectedDeliveryDate,
                                  @jakarta.validation.constraints.Size(max = 1000) String notes,
                                  @jakarta.validation.constraints.NotEmpty @jakarta.validation.Valid List<PurchaseLine> items,
                                  @jakarta.validation.constraints.DecimalMin("0.00") @jakarta.validation.constraints.Digits(integer = 10, fraction = 2) BigDecimal taxAmount,
                                  @jakarta.validation.constraints.DecimalMin("0.00") @jakarta.validation.constraints.Digits(integer = 10, fraction = 2) BigDecimal discountAmount) {}
    public record ReturnRequest(@jakarta.validation.constraints.NotNull Long itemId, @jakarta.validation.constraints.Min(1) int quantity,
                                @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 500) String reason) {}
    public record SupplierReturnResponse(Long orderId, Long itemId, Long productId, String productName, int quantity, String reason, java.time.Instant returnedAt) {}
    public record ReceiptResponse(Long id, Long itemId, String productName, int quantity, String actorName, java.time.Instant receivedAt) {}
    public record ReceiptLine(@jakarta.validation.constraints.NotNull Long itemId,
                              @jakarta.validation.constraints.Min(1) int quantity) {}
    public record ReceiptRequest(@jakarta.validation.constraints.NotEmpty @jakarta.validation.Valid List<ReceiptLine> items) {}
    public record SalesLine(@jakarta.validation.constraints.NotNull Long productId,
                            @jakarta.validation.constraints.Min(1) int quantity) {}
    public record SalesRequest(@jakarta.validation.constraints.NotNull Long customerId,
                               @jakarta.validation.constraints.NotEmpty @jakarta.validation.Valid List<SalesLine> items,
                               @jakarta.validation.constraints.DecimalMin("0.00") @jakarta.validation.constraints.Digits(integer = 10, fraction = 2) BigDecimal taxAmount,
                               @jakarta.validation.constraints.DecimalMin("0.00") @jakarta.validation.constraints.Digits(integer = 10, fraction = 2) BigDecimal discountAmount) {}
    public record FulfillmentLine(@jakarta.validation.constraints.NotNull Long itemId,
                                  @jakarta.validation.constraints.Min(1) int quantity) {}
    public record FulfillmentRequest(@jakarta.validation.constraints.NotEmpty @jakarta.validation.Valid List<FulfillmentLine> items) {}
    public record SalesReturnRequest(@jakarta.validation.constraints.NotNull Long itemId,
                                     @jakarta.validation.constraints.Min(1) int quantity,
                                     @jakarta.validation.constraints.NotNull CustomerReturnCondition condition,
                                     @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 500) String reason) {}
    public record SalesHistoryResponse(Long id, String fromStatus, String toStatus, String notes, String actorName,
                                       java.time.Instant changedAt) {}
    public record FulfillmentResponse(Long id, Long itemId, String productName, int quantity, String actorName,
                                      java.time.Instant fulfilledAt) {}
    public record CustomerReturnResponse(Long id, Long itemId, Long productId, String productName, int quantity,
                                         String condition, String reason, java.time.Instant returnedAt) {}
    public record FulfillmentOrderItem(Long itemId, String productName, String sku, int quantity, int fulfilledQuantity) {}
    public record FulfillmentOrderResponse(Long id, String orderNumber, String customerName, String status,
                                           List<FulfillmentOrderItem> items) {}

    public record OrderItemSummary(Long itemId, Long productId, String productName, int quantity,
                                   int receivedQuantity, int fulfilledQuantity, BigDecimal unitPrice) {}
    public record PurchaseResponse(Long id, Long supplierId, String orderNumber, String supplierName, String status, BigDecimal subtotal, BigDecimal taxAmount, BigDecimal discountAmount, BigDecimal total,
                                   LocalDate expectedDeliveryDate, String notes, java.time.Instant createdAt, List<OrderItemSummary> items) {
        static PurchaseResponse from(PurchaseOrder order) {
            return new PurchaseResponse(order.getId(), order.getSupplier().getId(), order.getOrderNumber(), order.getSupplier().getName(),
                    order.getStatus().name(), order.getSubtotal(), order.getTaxAmount(), order.getDiscountAmount(), order.getTotal(), order.getExpectedDeliveryDate(), order.getNotes(), order.getCreatedAt(),
                    order.getItems().stream().map(item -> new OrderItemSummary(item.getId(), item.getProduct().getId(),
                            item.getProduct().getName(), item.getQuantity(), item.getReceivedQuantity(), 0, item.getUnitCost())).toList());
        }
    }
    public record ReceivingItem(Long itemId, Long productId, String productName, int quantity, int receivedQuantity) {}
    public record ReceivingResponse(Long id, String orderNumber, String supplierName, String status, List<ReceivingItem> items) {}
    public record SalesResponse(Long id, String orderNumber, Long customerId, String customerName, String status, BigDecimal total,
                                BigDecimal subtotal, BigDecimal taxAmount, BigDecimal discountAmount,
                                java.time.Instant createdAt, List<OrderItemSummary> items) {
        static SalesResponse from(SalesOrder order) {
            return new SalesResponse(order.getId(), order.getOrderNumber(), order.getCustomer().getId(), order.getCustomer().getName(),
                    order.getStatus().name(), order.getTotal(), order.getSubtotal(), order.getTaxAmount(),
                    order.getDiscountAmount(), order.getCreatedAt(),
                    order.getItems().stream().map(item -> new OrderItemSummary(item.getId(), item.getProduct().getId(),
                            item.getProduct().getName(), item.getQuantity(), 0, item.getFulfilledQuantity(), item.getUnitPrice())).toList());
        }
    }
    public record OrderSummary(Long id, String orderNumber, String customerName, String supplierName,
                               String status, BigDecimal total, java.time.Instant createdAt) {}
}
