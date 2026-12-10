package com.stockpilot.notification;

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
@Table(name = "notifications")
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private UserEntity user;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationAudience audience = NotificationAudience.OPERATIONS;
    @Column(nullable = false, length = 300)
    private String message;
    @Column(nullable = false)
    private boolean resolved;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    protected Notification() {}
    public Notification(Product product, String message) {
        this.product = product; this.message = message; this.createdAt = Instant.now();
    }
    public Notification(Product product, UserEntity user, NotificationAudience audience, String message) {
        this.product = product; this.user = user; this.audience = audience;
        this.message = message; this.createdAt = Instant.now();
    }
    public void resolve() { resolved = true; }
    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public UserEntity getUser() { return user; }
    public NotificationAudience getAudience() { return audience; }
    public String getMessage() { return message; }
    public boolean isResolved() { return resolved; }
    public Instant getCreatedAt() { return createdAt; }
}
