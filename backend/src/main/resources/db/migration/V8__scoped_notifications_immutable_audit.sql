ALTER TABLE notifications
    ADD COLUMN audience VARCHAR(20) NOT NULL DEFAULT 'OPERATIONS',
    ADD COLUMN user_id BIGINT NULL,
    ADD CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES users(id),
    ADD INDEX idx_notification_audience (audience, resolved, created_at),
    ADD INDEX idx_notification_user (user_id, resolved, created_at);

CREATE TRIGGER audit_logs_no_update
BEFORE UPDATE ON audit_logs
FOR EACH ROW
SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Audit logs are append-only';

CREATE TRIGGER audit_logs_no_delete
BEFORE DELETE ON audit_logs
FOR EACH ROW
SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Audit logs are append-only';
