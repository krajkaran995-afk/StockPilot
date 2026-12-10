package com.stockpilot.orders;

import com.stockpilot.catalog.Product;
import com.stockpilot.user.UserEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "supplier_returns")
public class SupplierReturn {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "purchase_order_id", nullable = false) private PurchaseOrder order;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "purchase_order_item_id", nullable = false) private PurchaseOrderItem item;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false) private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "actor_id", nullable = false) private UserEntity actor;
    @Column(nullable = false) private int quantity;
    @Column(nullable = false, length = 500) private String reason;
    @Column(name = "returned_at", nullable = false) private Instant returnedAt = Instant.now();
    protected SupplierReturn() {}
    public SupplierReturn(PurchaseOrder order, PurchaseOrderItem item, Product product, UserEntity actor, int quantity, String reason) {
        this.order = order; this.item = item; this.product = product; this.actor = actor; this.quantity = quantity; this.reason = reason;
    }
    public Long getId() { return id; } public PurchaseOrder getOrder() { return order; } public PurchaseOrderItem getItem() { return item; }
    public Product getProduct() { return product; } public UserEntity getActor() { return actor; } public int getQuantity() { return quantity; } public String getReason() { return reason; } public Instant getReturnedAt() { return returnedAt; }
}
