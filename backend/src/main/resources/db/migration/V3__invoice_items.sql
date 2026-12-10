CREATE TABLE invoice_items (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    invoice_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(12,2) NOT NULL,
    line_total DECIMAL(12,2) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_invoice_items_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(id),
    CONSTRAINT fk_invoice_items_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT chk_invoice_item_quantity CHECK (quantity > 0),
    CONSTRAINT chk_invoice_item_prices CHECK (unit_price > 0 AND line_total >= 0),
    INDEX idx_invoice_items_invoice (invoice_id),
    INDEX idx_invoice_items_product (product_id)
) ENGINE=InnoDB;

INSERT INTO invoice_items (invoice_id, product_id, quantity, unit_price, line_total)
SELECT i.id, soi.product_id, soi.quantity, soi.unit_price,
       ROUND(soi.unit_price * soi.quantity, 2)
FROM invoices i
JOIN sales_orders so ON so.id = i.sales_order_id
JOIN sales_order_items soi ON soi.sales_order_id = so.id;
