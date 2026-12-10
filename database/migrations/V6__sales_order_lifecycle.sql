ALTER TABLE sales_orders
    ADD COLUMN subtotal DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN tax_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00;

UPDATE sales_orders SET subtotal = total;

ALTER TABLE sales_order_items
    ADD COLUMN fulfilled_quantity INT NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_so_item_fulfilled CHECK (fulfilled_quantity >= 0 AND fulfilled_quantity <= quantity);

UPDATE sales_order_items i
JOIN sales_orders o ON o.id = i.sales_order_id
SET i.fulfilled_quantity = i.quantity
WHERE o.status = 'FULFILLED';

CREATE TABLE sales_order_status_history (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sales_order_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    from_status VARCHAR(24),
    to_status VARCHAR(24) NOT NULL,
    notes VARCHAR(500),
    changed_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_sales_history_order FOREIGN KEY (sales_order_id) REFERENCES sales_orders(id),
    CONSTRAINT fk_sales_history_actor FOREIGN KEY (actor_id) REFERENCES users(id),
    INDEX idx_sales_history_order_time (sales_order_id, changed_at)
) ENGINE=InnoDB;

CREATE TABLE sales_fulfillments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sales_order_id BIGINT NOT NULL,
    sales_order_item_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    fulfilled_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_sales_fulfillment_order FOREIGN KEY (sales_order_id) REFERENCES sales_orders(id),
    CONSTRAINT fk_sales_fulfillment_item FOREIGN KEY (sales_order_item_id) REFERENCES sales_order_items(id),
    CONSTRAINT fk_sales_fulfillment_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_sales_fulfillment_actor FOREIGN KEY (actor_id) REFERENCES users(id),
    CONSTRAINT chk_sales_fulfillment_quantity CHECK (quantity > 0),
    INDEX idx_sales_fulfillment_order_time (sales_order_id, fulfilled_at)
) ENGINE=InnoDB;

CREATE TABLE customer_returns (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sales_order_id BIGINT NOT NULL,
    sales_order_item_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    item_condition VARCHAR(16) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    returned_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_customer_return_order FOREIGN KEY (sales_order_id) REFERENCES sales_orders(id),
    CONSTRAINT fk_customer_return_item FOREIGN KEY (sales_order_item_id) REFERENCES sales_order_items(id),
    CONSTRAINT fk_customer_return_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_customer_return_actor FOREIGN KEY (actor_id) REFERENCES users(id),
    CONSTRAINT chk_customer_return_quantity CHECK (quantity > 0),
    CONSTRAINT chk_customer_return_condition CHECK (item_condition IN ('SELLABLE', 'DAMAGED')),
    INDEX idx_customer_return_order_time (sales_order_id, returned_at)
) ENGINE=InnoDB;

INSERT INTO sales_order_status_history (sales_order_id, actor_id, from_status, to_status, notes, changed_at)
SELECT id, created_by, NULL, status, 'Status recorded during lifecycle migration.', updated_at
FROM sales_orders;
