package com.stockpilot.orders;

import com.stockpilot.catalog.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "sales_order_items")
public class SalesOrderItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sales_order_id", nullable = false)
    private SalesOrder salesOrder;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @Column(nullable = false)
    private int quantity;
    @Column(name = "fulfilled_quantity", nullable = false)
    private int fulfilledQuantity;
    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;
    protected SalesOrderItem() {}
    public SalesOrderItem(Product product, int quantity, BigDecimal unitPrice) {
        this.product = product; this.quantity = quantity; this.unitPrice = unitPrice;
    }
    public void fulfill(int amount) {
        if (amount <= 0 || (long) fulfilledQuantity + amount > quantity) {
            throw new IllegalArgumentException("Fulfilled quantity exceeds the outstanding order quantity.");
        }
        fulfilledQuantity += amount;
    }
    public void setSalesOrder(SalesOrder salesOrder) { this.salesOrder = salesOrder; }
    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public int getQuantity() { return quantity; }
    public int getFulfilledQuantity() { return fulfilledQuantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
}
