CREATE TABLE users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(140) NOT NULL,
    email VARCHAR(190) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(32) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    INDEX idx_users_active_role (active, role)
) ENGINE=InnoDB;

CREATE TABLE categories (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(500),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE suppliers (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(160) NOT NULL,
    contact_person VARCHAR(140),
    email VARCHAR(190),
    phone VARCHAR(40),
    address VARCHAR(500),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    notes VARCHAR(1000),
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    INDEX idx_suppliers_name (name),
    INDEX idx_suppliers_active (active)
) ENGINE=InnoDB;

CREATE TABLE customers (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(160) NOT NULL,
    email VARCHAR(190) UNIQUE,
    phone VARCHAR(40),
    billing_address VARCHAR(500),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    INDEX idx_customers_name (name)
) ENGINE=InnoDB;

CREATE TABLE products (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sku VARCHAR(60) NOT NULL UNIQUE,
    name VARCHAR(160) NOT NULL,
    description VARCHAR(1000),
    category_id BIGINT NOT NULL,
    unit VARCHAR(30) NOT NULL,
    cost_price DECIMAL(12,2) NOT NULL,
    selling_price DECIMAL(12,2) NOT NULL,
    reorder_threshold INT NOT NULL,
    quantity_on_hand INT NOT NULL DEFAULT 0,
    quantity_reserved INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(id),
    CONSTRAINT chk_product_prices CHECK (cost_price >= 0 AND selling_price > 0),
    CONSTRAINT chk_product_stock CHECK (quantity_on_hand >= 0 AND quantity_reserved >= 0 AND quantity_reserved <= quantity_on_hand),
    CONSTRAINT chk_product_reorder CHECK (reorder_threshold >= 0),
    INDEX idx_products_category_active (category_id, active),
    INDEX idx_products_name (name),
    INDEX idx_products_stock (active, quantity_on_hand, reorder_threshold)
) ENGINE=InnoDB;

CREATE TABLE purchase_orders (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_number VARCHAR(40) NOT NULL UNIQUE,
    supplier_id BIGINT NOT NULL,
    created_by BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    expected_delivery_date DATE,
    total DECIMAL(12,2) NOT NULL,
    notes VARCHAR(1000),
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_purchase_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id),
    CONSTRAINT fk_purchase_user FOREIGN KEY (created_by) REFERENCES users(id),
    INDEX idx_purchase_status_created (status, created_at),
    INDEX idx_purchase_supplier (supplier_id)
) ENGINE=InnoDB;

CREATE TABLE purchase_order_items (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    purchase_order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    received_quantity INT NOT NULL DEFAULT 0,
    unit_cost DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_po_item_order FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders(id),
    CONSTRAINT fk_po_item_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT chk_po_item_quantity CHECK (quantity > 0 AND received_quantity >= 0 AND received_quantity <= quantity),
    CONSTRAINT chk_po_item_cost CHECK (unit_cost > 0),
    INDEX idx_po_items_order (purchase_order_id)
) ENGINE=InnoDB;

CREATE TABLE sales_orders (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_number VARCHAR(40) NOT NULL UNIQUE,
    customer_id BIGINT NOT NULL,
    created_by BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    total DECIMAL(12,2) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_sales_customer FOREIGN KEY (customer_id) REFERENCES customers(id),
    CONSTRAINT fk_sales_user FOREIGN KEY (created_by) REFERENCES users(id),
    INDEX idx_sales_status_created (status, created_at),
    INDEX idx_sales_customer (customer_id)
) ENGINE=InnoDB;

CREATE TABLE sales_order_items (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sales_order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_so_item_order FOREIGN KEY (sales_order_id) REFERENCES sales_orders(id),
    CONSTRAINT fk_so_item_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT chk_so_item_values CHECK (quantity > 0 AND unit_price > 0),
    INDEX idx_so_items_order (sales_order_id),
    INDEX idx_so_items_product (product_id)
) ENGINE=InnoDB;

CREATE TABLE stock_movements (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    type VARCHAR(24) NOT NULL,
    quantity INT NOT NULL,
    reference VARCHAR(50),
    reason VARCHAR(300) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_movement_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_movement_actor FOREIGN KEY (actor_id) REFERENCES users(id),
    INDEX idx_movement_product_time (product_id, created_at),
    INDEX idx_movement_type_time (type, created_at)
) ENGINE=InnoDB;

CREATE TABLE invoices (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    invoice_number VARCHAR(40) NOT NULL UNIQUE,
    sales_order_id BIGINT NOT NULL UNIQUE,
    issued_at TIMESTAMP(6) NOT NULL,
    total DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_invoice_order FOREIGN KEY (sales_order_id) REFERENCES sales_orders(id)
) ENGINE=InnoDB;

CREATE TABLE notifications (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    product_id BIGINT,
    message VARCHAR(300) NOT NULL,
    resolved BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_notification_product FOREIGN KEY (product_id) REFERENCES products(id),
    INDEX idx_notification_resolved (resolved, created_at)
) ENGINE=InnoDB;

CREATE TABLE audit_logs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    actor_id BIGINT NOT NULL,
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(80) NOT NULL,
    entity_id VARCHAR(80) NOT NULL,
    request_id VARCHAR(80),
    summary VARCHAR(1000),
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES users(id),
    INDEX idx_audit_entity (entity_type, entity_id, created_at),
    INDEX idx_audit_actor_time (actor_id, created_at)
) ENGINE=InnoDB;
