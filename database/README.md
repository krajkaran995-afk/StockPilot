# StockPilot database

MySQL 8.4 / InnoDB. The Flyway runtime migration is maintained at `backend/src/main/resources/db/migration/`. The copy in `database/migrations/` is provided for database review and documentation; keep both synchronized when adding migrations.

## Current schema

Runtime migrations currently extend through V8. V7 adds invoice lifecycle and payment ledgers, supplier bills/payments, and invoice snapshots. V8 scopes notifications by role audience or user and prevents audit-log updates/deletes. Both migrations preserve existing rows. The migration review copies are maintained under `database/migrations/`.

The initial migration defines the relational schema for users, catalogue, contacts, inventory, purchasing, sales, invoices, notifications and audit history. Monetary values use fixed-precision DECIMAL columns and relationships are enforced with foreign keys.

## Apply

Spring Boot runs Flyway automatically on startup. Do not run the migration manually against the same schema. For a fresh local database, use the root Docker Compose stack.

## Setup

### Docker
1. Copy `.env.example` to `.env` at the repository root.
2. Replace placeholder passwords and JWT secrets.
3. Run `docker compose up --build mysql backend ai-service frontend`.
4. Flyway applies migrations in filename order at backend startup.

### Manual MySQL
1. Create the database and least-privileged application user:

```sql
CREATE DATABASE stockpilot CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'stockpilot'@'localhost' IDENTIFIED BY 'replace-with-a-long-password';
GRANT ALL PRIVILEGES ON stockpilot.* TO 'stockpilot'@'localhost';
FLUSH PRIVILEGES;
```

2. Set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` before starting Spring Boot.
3. Let Flyway apply all versioned migrations in order; do not apply review-copy SQL manually.

## Migration policy
- `V1__core_schema.sql` is the initial schema and must not be edited after deployment.
- Add subsequent changes as `V2__...`, `V3__...`, and so on.
- Runtime migrations are in `backend/src/main/resources/db/migration/`.
- Review copies are maintained in `database/migrations/`.
- The seed script in `database/seeds/` contains fictional local-development records only.

## Data safety

Do not commit `.env`, backups, production exports, or real customer information. `docker compose down` preserves the named volume; `docker compose down -v` deletes it.
