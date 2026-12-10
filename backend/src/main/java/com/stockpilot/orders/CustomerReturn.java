package com.stockpilot.orders;

import com.stockpilot.catalog.Product;
import com.stockpilot.user.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "customer_returns")
public class CustomerReturn {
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
    @Enumerated(EnumType.STRING)
    @Column(name = "item_condition", nullable = false, length = 16)
    private CustomerReturnCondition condition;
    @Column(nullable = false, length = 500)
    private String reason;
    @Column(name = "returned_at", nullable = false)
    private Instant returnedAt = Instant.now();

    protected CustomerReturn() {}
    public CustomerReturn(SalesOrder order, SalesOrderItem item, Product product, UserEntity actor, int quantity,
                          CustomerReturnCondition condition, String reason) {
        this.order = order;
        this.item = item;
        this.product = product;
        this.actor = actor;
        this.quantity = quantity;
        this.condition = condition;
        this.reason = reason;
    }
    public Long getId() { return id; }
    public SalesOrder getOrder() { return order; }
    public SalesOrderItem getItem() { return item; }
    public Product getProduct() { return product; }
    public UserEntity getActor() { return actor; }
    public int getQuantity() { return quantity; }
    public CustomerReturnCondition getCondition() { return condition; }
    public String getReason() { return reason; }
    public Instant getReturnedAt() { return returnedAt; }
}
