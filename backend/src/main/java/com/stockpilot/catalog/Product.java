package com.stockpilot.catalog;

import com.stockpilot.common.AuditedEntity;
import com.stockpilot.contact.Supplier;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product extends AuditedEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 60)
    private String sku;
    @Column(nullable = false, length = 160)
    private String name;
    @Column(length = 1000)
    private String description;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;
    @Column(nullable = false, length = 30)
    private String unit;
    @Column(name = "cost_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal costPrice;
    @Column(name = "selling_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal sellingPrice;
    @Column(name = "reorder_threshold", nullable = false)
    private int reorderThreshold;
    @Column(name = "quantity_on_hand", nullable = false)
    private int quantityOnHand;
    @Column(name = "quantity_reserved", nullable = false)
    private int quantityReserved;
    @Column(nullable = false)
    private boolean active = true;
    @Version
    private long version;

    protected Product() {}
    public Product(String sku, String name, String description, Category category, String unit,
                   BigDecimal costPrice, BigDecimal sellingPrice, int reorderThreshold) {
        this(sku, name, description, category, null, unit, costPrice, sellingPrice, reorderThreshold);
    }
    public Product(String sku, String name, String description, Category category, Supplier supplier, String unit,
                   BigDecimal costPrice, BigDecimal sellingPrice, int reorderThreshold) {
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.category = category;
        this.supplier = supplier;
        this.unit = unit;
        this.costPrice = costPrice;
        this.sellingPrice = sellingPrice;
        this.reorderThreshold = reorderThreshold;
    }
    public void update(String sku, String name, String description, Category category, Supplier supplier, String unit,
                       BigDecimal costPrice, BigDecimal sellingPrice, int reorderThreshold) {
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.category = category;
        this.supplier = supplier;
        this.unit = unit;
        this.costPrice = costPrice;
        this.sellingPrice = sellingPrice;
        this.reorderThreshold = reorderThreshold;
    }
    public void receive(int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("Receipt quantity must be positive.");
        long receivedQuantity = (long) quantityOnHand + quantity;
        if (receivedQuantity > Integer.MAX_VALUE) throw new IllegalArgumentException("Receipt exceeds supported stock quantity.");
        quantityOnHand = (int) receivedQuantity;
    }
    public void adjust(int quantity) {
        if (quantity == 0) throw new IllegalArgumentException("Adjustment quantity cannot be zero.");
        long adjustedQuantity = (long) quantityOnHand + quantity;
        if (adjustedQuantity < quantityReserved) throw new IllegalStateException("Adjustment would reduce available stock below zero.");
        if (adjustedQuantity > Integer.MAX_VALUE) throw new IllegalArgumentException("Adjustment exceeds supported stock quantity.");
        quantityOnHand = (int) adjustedQuantity;
    }
    public void reserve(int quantity) {
        if (quantity <= 0 || quantityOnHand - quantityReserved < quantity) throw new IllegalStateException("Insufficient available stock.");
        quantityReserved = Math.addExact(quantityReserved, quantity);
    }
    public void release(int quantity) {
        if (quantity <= 0 || quantityReserved < quantity) throw new IllegalStateException("Reservation quantity is invalid.");
        quantityReserved -= quantity;
    }
    public void fulfill(int quantity) {
        if (quantity <= 0 || quantityReserved < quantity || quantityOnHand < quantity) throw new IllegalStateException("Reserved stock is not available for fulfilment.");
        quantityReserved -= quantity;
        quantityOnHand -= quantity;
    }
    public Long getId() { return id; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Category getCategory() { return category; }
    public Supplier getSupplier() { return supplier; }
    public String getUnit() { return unit; }
    public BigDecimal getCostPrice() { return costPrice; }
    public BigDecimal getSellingPrice() { return sellingPrice; }
    public int getReorderThreshold() { return reorderThreshold; }
    public int getQuantityOnHand() { return quantityOnHand; }
    public int getQuantityReserved() { return quantityReserved; }
    public boolean isActive() { return active; }
    public long getVersion() { return version; }
    public void deactivate() { active = false; }
}
