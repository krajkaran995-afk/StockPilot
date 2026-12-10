-- Fictional development seed data only.
-- The application seeder is preferred because it creates the BCrypt admin account.
INSERT IGNORE INTO categories (name, description, active, created_at, updated_at)
VALUES ('Accessories', 'Fictional accessories for local demonstrations', TRUE, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6));
