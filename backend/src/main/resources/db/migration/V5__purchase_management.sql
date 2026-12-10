ALTER TABLE purchase_orders
    ADD COLUMN subtotal DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN tax_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN approved_by BIGINT NULL,
    ADD COLUMN approved_at TIMESTAMP(6) NULL,
    ADD CONSTRAINT fk_purchase_approved_by FOREIGN KEY (approved_by) REFERENCES users(id);

UPDATE purchase_orders SET subtotal = total;

CREATE TABLE purchase_receipts (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    purchase_order_id BIGINT NOT NULL,
    purchase_order_item_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    received_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_receipt_order FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders(id),
    CONSTRAINT fk_receipt_item FOREIGN KEY (purchase_order_item_id) REFERENCES purchase_order_items(id),
    CONSTRAINT fk_receipt_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_receipt_actor FOREIGN KEY (actor_id) REFERENCES users(id),
    CONSTRAINT chk_receipt_quantity CHECK (quantity > 0),
    INDEX idx_receipt_order_time (purchase_order_id, received_at)
) ENGINE=InnoDB;

CREATE TABLE supplier_returns (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    purchase_order_id BIGINT NOT NULL,
    purchase_order_item_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    returned_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_return_order FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders(id),
    CONSTRAINT fk_return_item FOREIGN KEY (purchase_order_item_id) REFERENCES purchase_order_items(id),
    CONSTRAINT fk_return_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_return_actor FOREIGN KEY (actor_id) REFERENCES users(id),
    CONSTRAINT chk_return_quantity CHECK (quantity > 0),
    INDEX idx_return_order_time (purchase_order_id, returned_at)
) ENGINE=InnoDB;
