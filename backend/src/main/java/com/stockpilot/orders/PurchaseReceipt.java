package com.stockpilot.orders;

import com.stockpilot.catalog.Product;
import com.stockpilot.user.UserEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "purchase_receipts")
public class PurchaseReceipt {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "purchase_order_id", nullable = false) private PurchaseOrder order;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "purchase_order_item_id", nullable = false) private PurchaseOrderItem item;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id", nullable = false) private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "actor_id", nullable = false) private UserEntity actor;
    @Column(nullable = false) private int quantity;
    @Column(name = "received_at", nullable = false) private Instant receivedAt = Instant.now();
    protected PurchaseReceipt() {}
    public PurchaseReceipt(PurchaseOrder order, PurchaseOrderItem item, Product product, UserEntity actor, int quantity) {
        this.order = order; this.item = item; this.product = product; this.actor = actor; this.quantity = quantity;
    }
    public Long getId() { return id; } public PurchaseOrder getOrder() { return order; } public PurchaseOrderItem getItem() { return item; }
    public Product getProduct() { return product; } public UserEntity getActor() { return actor; } public int getQuantity() { return quantity; } public Instant getReceivedAt() { return receivedAt; }
}
