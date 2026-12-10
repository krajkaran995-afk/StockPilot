ALTER TABLE products
    ADD COLUMN supplier_id BIGINT NULL,
    ADD CONSTRAINT fk_products_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id),
    ADD INDEX idx_products_supplier_active (supplier_id, active);
