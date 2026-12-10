package com.stockpilot.inventory;

import com.stockpilot.catalog.Product;
import com.stockpilot.common.AuditedEntity;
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

@Entity
@Table(name = "stock_movements")
public class StockMovement extends AuditedEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false)
    private UserEntity actor;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private MovementType type;
    @Column(nullable = false)
    private int quantity;
    @Column(length = 50)
    private String reference;
    @Column(nullable = false, length = 300)
    private String reason;

    protected StockMovement() {}
    public StockMovement(Product product, UserEntity actor, MovementType type, int quantity, String reference, String reason) {
        this.product = product;
        this.actor = actor;
        this.type = type;
        this.quantity = quantity;
        this.reference = reference;
        this.reason = reason;
    }
    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public UserEntity getActor() { return actor; }
    public MovementType getType() { return type; }
    public int getQuantity() { return quantity; }
    public String getReference() { return reference; }
    public String getReason() { return reason; }
}
