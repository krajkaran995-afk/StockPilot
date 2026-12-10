package com.stockpilot.orders;

import com.stockpilot.catalog.Product;
import com.stockpilot.user.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "sales_fulfillments")
public class SalesFulfillment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sales_order_id", nullable = false)
    private SalesOrder order;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sales_order_item_id", nullable = false)
    private SalesOrderItem item;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false)
    private UserEntity actor;
    @Column(nullable = false)
    private int quantity;
    @Column(name = "fulfilled_at", nullable = false)
    private Instant fulfilledAt = Instant.now();

    protected SalesFulfillment() {}
    public SalesFulfillment(SalesOrder order, SalesOrderItem item, Product product, UserEntity actor, int quantity) {
        this.order = order;
        this.item = item;
        this.product = product;
        this.actor = actor;
        this.quantity = quantity;
    }
    public Long getId() { return id; }
    public SalesOrder getOrder() { return order; }
    public SalesOrderItem getItem() { return item; }
    public Product getProduct() { return product; }
    public UserEntity getActor() { return actor; }
    public int getQuantity() { return quantity; }
    public Instant getFulfilledAt() { return fulfilledAt; }
}
