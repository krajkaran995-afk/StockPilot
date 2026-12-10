ALTER TABLE invoices
    MODIFY COLUMN issued_at TIMESTAMP(6) NULL,
    ADD COLUMN subtotal DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN tax_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN billing_address VARCHAR(500),
    ADD COLUMN due_date DATE,
    ADD COLUMN status VARCHAR(24) NOT NULL DEFAULT 'ISSUED';

UPDATE invoices i
JOIN sales_orders o ON o.id = i.sales_order_id
JOIN customers c ON c.id = o.customer_id
SET i.subtotal = o.subtotal,
    i.tax_amount = o.tax_amount,
    i.discount_amount = o.discount_amount,
    i.billing_address = c.billing_address;

ALTER TABLE invoices
    ADD CONSTRAINT chk_invoice_status CHECK (status IN ('DRAFT', 'ISSUED', 'PARTIALLY_PAID', 'PAID', 'OVERDUE', 'CANCELLED')),
    ADD INDEX idx_invoice_status_due (status, due_date),
    ADD INDEX idx_invoice_issued (issued_at);

ALTER TABLE invoice_items
    ADD COLUMN product_name VARCHAR(160) NOT NULL DEFAULT '',
    ADD COLUMN product_description VARCHAR(1000);

UPDATE invoice_items i
JOIN products p ON p.id = i.product_id
SET i.product_name = p.name,
    i.product_description = p.description;

CREATE TABLE invoice_payments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    invoice_id BIGINT NOT NULL,
    recorded_by BIGINT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    method VARCHAR(24) NOT NULL,
    transaction_reference VARCHAR(120),
    idempotency_key VARCHAR(64) NOT NULL UNIQUE,
    paid_at TIMESTAMP(6) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_invoice_payment_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(id),
    CONSTRAINT fk_invoice_payment_actor FOREIGN KEY (recorded_by) REFERENCES users(id),
    CONSTRAINT chk_invoice_payment_amount CHECK (amount > 0),
    CONSTRAINT chk_invoice_payment_method CHECK (method IN ('CASH', 'BANK_TRANSFER', 'CARD', 'UPI', 'OTHER')),
    UNIQUE KEY uq_invoice_payment_reference (invoice_id, transaction_reference),
    INDEX idx_invoice_payment_time (invoice_id, paid_at)
) ENGINE=InnoDB;

CREATE TABLE invoice_payment_reversals (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    payment_id BIGINT NOT NULL UNIQUE,
    reversed_by BIGINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    reversed_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_payment_reversal_payment FOREIGN KEY (payment_id) REFERENCES invoice_payments(id),
    CONSTRAINT fk_payment_reversal_actor FOREIGN KEY (reversed_by) REFERENCES users(id),
    INDEX idx_payment_reversal_time (reversed_at)
) ENGINE=InnoDB;

CREATE TABLE supplier_bills (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    supplier_id BIGINT NOT NULL,
    purchase_order_id BIGINT NOT NULL UNIQUE,
    recorded_by BIGINT NOT NULL,
    supplier_invoice_number VARCHAR(120) NOT NULL,
    issued_date DATE NOT NULL,
    due_date DATE,
    amount DECIMAL(12,2) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_supplier_bill_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id),
    CONSTRAINT fk_supplier_bill_purchase_order FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders(id),
    CONSTRAINT fk_supplier_bill_actor FOREIGN KEY (recorded_by) REFERENCES users(id),
    CONSTRAINT chk_supplier_bill_amount CHECK (amount > 0),
    UNIQUE KEY uq_supplier_bill_number (supplier_id, supplier_invoice_number),
    INDEX idx_supplier_bill_due (supplier_id, due_date)
) ENGINE=InnoDB;

CREATE TABLE supplier_payments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    supplier_bill_id BIGINT NOT NULL,
    recorded_by BIGINT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    method VARCHAR(24) NOT NULL,
    transaction_reference VARCHAR(120),
    idempotency_key VARCHAR(64) NOT NULL UNIQUE,
    paid_at TIMESTAMP(6) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_supplier_payment_bill FOREIGN KEY (supplier_bill_id) REFERENCES supplier_bills(id),
    CONSTRAINT fk_supplier_payment_actor FOREIGN KEY (recorded_by) REFERENCES users(id),
    CONSTRAINT chk_supplier_payment_amount CHECK (amount > 0),
    CONSTRAINT chk_supplier_payment_method CHECK (method IN ('CASH', 'BANK_TRANSFER', 'CARD', 'UPI', 'OTHER')),
    UNIQUE KEY uq_supplier_payment_reference (supplier_bill_id, transaction_reference),
    INDEX idx_supplier_payment_time (supplier_bill_id, paid_at)
) ENGINE=InnoDB;

CREATE TABLE supplier_payment_reversals (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    payment_id BIGINT NOT NULL UNIQUE,
    reversed_by BIGINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    reversed_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_supplier_payment_reversal_payment FOREIGN KEY (payment_id) REFERENCES supplier_payments(id),
    CONSTRAINT fk_supplier_payment_reversal_actor FOREIGN KEY (reversed_by) REFERENCES users(id),
    INDEX idx_supplier_payment_reversal_time (reversed_at)
) ENGINE=InnoDB;
