# StockPilot Enterprise

StockPilot is an inventory, purchasing, and sales operations application for small retailers. It combines a responsive React client with a Spring Boot REST API and a MySQL relational database.

> This repository is a local-development and evaluation starter. The core product, stock reservation, purchase receipt, sales fulfilment, authentication, and invoice workflows are implemented. Review the [known limitations](#known-limitations) before using it as a production system.

## Features

- JWT sign-in with BCrypt password hashing and `ADMIN`, `INVENTORY_MANAGER`, and `SALES_STAFF` roles.
- Product and category catalogues with SKU uniqueness, search, pagination, and soft deactivation.
- Supplier and customer records.
- Stock-on-hand and reservation invariant: **available = on hand - reserved**; available stock cannot become negative.
- Append-only stock movement records for adjustments, purchase receipts, reservations, releases, and sales.
- Draft purchase orders, submission, partial/full receipt, and transaction-safe stock updates.
- Draft sales orders, server-calculated prices, transactional confirmation/reservation, fulfilment, and cancellation.
- Database-backed dashboard, reorder alerts, audit history, and reports.
- Invoice issuance for fulfilled orders and server-generated PDF download.
- Responsive light/dark dashboard, mobile navigation, loading/error/empty states, Docker Compose, and CI.

## Technology

- **Frontend:** React 18, TypeScript, Vite, React Router, TanStack Query, Axios, React Hook Form/Zod dependencies, Tailwind CSS, Lucide, Vitest, Testing Library.
- **Backend:** Java 25 (LTS), Spring Boot 3.5, Spring Web, Data JPA, Security, Bean Validation, Actuator, Flyway, Springdoc OpenAPI, JUnit 5.
- **Data:** MySQL 8.4 / InnoDB, Flyway SQL migrations, foreign keys, indexes, and `DECIMAL(12,2)` monetary values.
- **Operations:** Docker Compose, multi-stage images, GitHub Actions.

## Architecture

```mermaid
flowchart LR
  Browser[React + TypeScript SPA] -->|HTTPS / JSON, JWT| API[Spring Boot REST API]
  API --> Auth[JWT Security + Role Checks]
  API --> Services[Transactional Business Services]
  Services --> Repos[Spring Data JPA]
  Repos --> DB[(MySQL 8 / InnoDB)]
  API --> PDF[Invoice PDF generation]
  API --> Docs[OpenAPI / Swagger UI]
```

### DFD Level 0

```mermaid
flowchart LR
  Staff[Retail staff and administrators] -->|Products, orders, stock actions| System[StockPilot Enterprise]
  System -->|Inventory, alerts, reports, invoices| Staff
  System <-->|Persisted records| Database[(MySQL)]
```

### DFD Level 1

```mermaid
flowchart LR
  User[Authenticated user] --> Auth[1. Authenticate and authorize]
  Auth --> Catalog[2. Manage catalogue and contacts]
  Auth --> Purchase[3. Create and receive purchase orders]
  Auth --> Sales[4. Confirm and fulfil sales orders]
  Catalog <--> DB[(MySQL)]
  Purchase <--> DB
  Sales <--> DB
  Purchase --> Ledger[5. Stock ledger, alerts, and audit]
  Sales --> Ledger
  Ledger <--> DB
  DB --> Reports[6. Dashboard and reports]
  DB --> Invoice[7. Invoice PDF]
  Reports --> User
  Invoice --> User
```

### Database ER diagram

```mermaid
erDiagram
  USERS ||--o{ PURCHASE_ORDERS : creates
  USERS ||--o{ SALES_ORDERS : creates
  USERS ||--o{ STOCK_MOVEMENTS : performs
  USERS ||--o{ AUDIT_LOGS : generates
  CATEGORIES ||--o{ PRODUCTS : groups
  SUPPLIERS ||--o{ PURCHASE_ORDERS : receives
  CUSTOMERS ||--o{ SALES_ORDERS : places
  PURCHASE_ORDERS ||--|{ PURCHASE_ORDER_ITEMS : contains
  PRODUCTS ||--o{ PURCHASE_ORDER_ITEMS : ordered
  SALES_ORDERS ||--|{ SALES_ORDER_ITEMS : contains
  PRODUCTS ||--o{ SALES_ORDER_ITEMS : sold
  PRODUCTS ||--o{ STOCK_MOVEMENTS : tracks
  SALES_ORDERS ||--o| INVOICES : billed
  PRODUCTS ||--o{ NOTIFICATIONS : triggers
```

## Run locally with Docker Compose

Requirements: Docker Desktop with Compose v2.

1. Copy `.env.example` to `.env`.
2. Replace the database and JWT placeholders with unique random values. Use a JWT secret of at least 32 bytes.
3. Keep `APP_SEED_DEMO=false` for an empty workspace, or set it to `true` for fictional local demo records.
4. Configure `SEED_ADMIN_EMAIL` and `SEED_ADMIN_PASSWORD` (at least 12 characters). The example leaves them blank intentionally; the application creates the first administrator only if both are provided, and only if that email is not already registered.
5. Start services:

```powershell
Copy-Item .env.example .env
# Edit .env to replace every placeholder.
docker compose up --build
```

Open:

- Frontend: <http://localhost:5173>
- API health: <http://localhost:8080/actuator/health>
- Swagger UI: <http://localhost:8080/swagger-ui.html>

The database schema is applied automatically by Flyway. The MySQL data is stored in the `stockpilot_mysql` named volume. To stop the services without removing database data, run `docker compose down`.

## Run frontend without Docker

Requirements: Node.js 22+.

```powershell
npm ci
$env:VITE_API_URL = "http://localhost:8080/api/v1"
npm run dev
```

Vite listens on <http://localhost:5173>. Start the backend and MySQL separately, with CORS configured for this origin.

## Run backend without Docker

Requirements: Java 25 (LTS) and Maven 3.9+.

Create a MySQL 8 database and local user, then set the environment variables before starting Spring Boot:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/stockpilot?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME = "stockpilot"
$env:DB_PASSWORD = "your-local-database-password"
$env:JWT_SECRET = "replace-with-at-least-32-random-bytes-for-local-development"
$env:FRONTEND_ORIGIN = "http://localhost:5173"
$env:SEED_ADMIN_EMAIL = "admin@example.test"
$env:SEED_ADMIN_PASSWORD = "replace-with-a-password-of-at-least-12-characters"
$env:APP_SEED_DEMO = "false"
mvn -f backend/pom.xml spring-boot:run
```

`SEED_ADMIN_PASSWORD` is never returned by an endpoint. Do not reuse the development credentials in a public deployment. Do not expose MySQL to an untrusted network.

### Demo data

Demo data is opt-in and only runs when the catalogue is empty and `APP_SEED_DEMO=true`. It creates fictional products, categories, contacts, opening stock movements, purchase activity, and completed sales history. A configured administrator is required. The demo accounts and business records use reserved `.test` email addresses; no external services are contacted.

## Workflows

### Inventory

Product edits cannot change stock balances. Use the stock adjustment endpoint with a reason; the backend locks the product, checks reservations, records the actor and movement, and updates any unresolved low-stock alert.

### Purchasing

Create a purchase order with product lines, submit it, then receive outstanding quantities. A receipt updates the purchase item, on-hand quantity, stock ledger, notifications, and audit record in one transaction. Duplicate or excess receipts are rejected.

### Sales

Create a draft order. Confirmation locks the order and products in stable product-ID order, checks all lines, reserves available units, and writes ledger entries transactionally. A failure rolls back the full confirmation. Fulfilment converts reservations into deductions; cancellation releases reservations. Confirmation is idempotent while the order remains confirmed.

## API overview

API routes use the `/api/v1` prefix. Interactive OpenAPI docs run at `/swagger-ui.html`.

| Area | Routes |
|---|---|
| Authentication | `POST /auth/login` |
| Products / categories | `GET, POST /products`; `PUT, DELETE /products/{id}`; `GET, POST /categories` |
| Contacts | `GET, POST /suppliers`; `GET, POST /customers` |
| Inventory | `POST /inventory/{productId}/adjustments`; `GET /stock-movements` |
| Purchasing | `GET, POST /purchase-orders`; `POST /purchase-orders/{id}/submit`; `POST /purchase-orders/{id}/receipts` |
| Sales | `GET, POST /sales-orders`; `POST /sales-orders/{id}/confirm`, `/fulfill`, `/cancel` |
| Billing | `GET, POST /invoices`; `GET /invoices/{id}/pdf` |
| Reporting | `GET /reports/dashboard?days=30`; `GET /reports/summary` |
| Operations | `GET /notifications`; `PATCH /notifications/{id}/resolve`; `GET /audit-logs`; `GET, POST /users`; `GET /settings` |

Collection endpoints support Spring pagination (`page`, `size`, and `sort`).

## Testing and builds

```powershell
npm ci
npm test
npm run build
mvn -B -f backend/pom.xml test
mvn -B -f backend/pom.xml verify
```

Backend tests include stock invariant checks. The transactional sales confirmation uses pessimistic database locks on the order and all relevant products, so two confirmations cannot reserve the same final units.

## Screenshots

Screenshots will be added after a real application instance is launched and captured. No screenshots or hosted deployment are claimed in this repository yet.

## Known limitations

- The first implementation intentionally prioritizes the main stock and order workflows. Category, supplier, and customer collection views are available; richer edit/detail screens, CSV exports, and advanced report filters are not yet included.
- Email delivery, external payment processing, and organization-level multi-tenancy are not implemented.
- JWTs expire after a configurable interval; explicit token denylisting/revocation is not included. Deactivating a user prevents further API requests.
- The test suite contains unit and route tests, not a MySQL-backed concurrent integration suite. Run the acceptance scenario against a disposable MySQL instance before production use.
- PDF invoice presentation is a compact printable layout rather than a branded template editor.
- Configure secrets, TLS termination, database backups, rate limiting, monitoring, and operational policies before production deployment.

## Future enhancements

- MySQL Testcontainers workflows for rollback and simultaneous-order acceptance tests.
- CSV exports, richer report dimensions, supplier/customer detail and edit views.
- Persisted JWT revocation, stronger audit correlation IDs, and admin user deactivation.
- Configurable invoice branding and tax/discount rules.
- Per-organization data isolation and production deployment automation.
