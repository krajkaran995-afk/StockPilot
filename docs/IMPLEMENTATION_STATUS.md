# StockPilot Implementation Status

## Completed implementation status

### Phase 1 audit

### Existing structure
- The project has useful source code under the workspace root.
- `Frontend/` is the implemented React/Vite application.
- `backend/` contains the Spring Boot API and Python FastAPI AI service.
- `database/` contains a migration review copy, ER diagram, and README.
- The Docker Compose stack and root environment example already exist.
- The frontend and backend source code have existing working implementations for authentication, catalogues, inventory, purchase/sales, invoices, reports, notifications, and audit logs.

### Existing features
- JWT login and protected frontend routes.
- Dashboard metrics and sales series.
- Product and category APIs.
- Supplier/customer APIs.
- Pessimistic-lock stock adjustments and order workflows.
- Purchase partial receipts.
- Sales reservation, fulfilment, cancellation, and overselling checks.
- Invoice PDF and server-generated invoice numbers.
- Stock movement ledger and notifications.
- Audit logs and initial administrator seeding.
- FastAPI forecast and rules/Ollama assistant endpoints.
- Docker Compose for MySQL, backend, frontend, and AI service.

### Missing or incomplete
- The required `frontend/` folder is missing; the implementation is in `Frontend/`, creating a Windows/Linux case-mismatch risk.
- The AI service is inside `backend/ai-service/` instead of the required top-level `ai-service/`.
- AI routes are not present in the visible main navigation.
- Stock movements are embedded in the inventory page but need an independent module route.
- Category, supplier, customer, user, report, and audit pages rely partly on `SimpleDataPage` and lack complete edit/detail/search/pagination behavior.
- Products lack a dedicated details view and sorting controls.
- Several management APIs have incomplete update/deactivate workflows.
- The role name `INVENTORY_MANAGER` is inconsistent with the requested `INVENTORY_STAFF`.
- The migration lacks dedicated `roles` and `user_roles` tables; user roles are currently a column and enum.
- No seed migration/data folder exists.
- The database migration copy must remain synchronized with the runtime migration.
- AI forecasting requires at least 3 observations and currently does not clearly distinguish insufficient-data baseline behavior.
- Backend, controller, integration, concurrency, and security test coverage is minimal.
- Maven is not available on the current shell PATH, so backend tests could not run in this environment.
- Docker Desktop was not assumed and could not be verified by this audit.

### Build/test baseline
- Frontend tests: 2 tests passed.
- Frontend production build: passed.
- AI tests: collection failed because FastAPI is not installed in the current Python environment.
- Backend tests: not run because `mvn` is not available on PATH.

### Security findings
- `.env` files are ignored and `.env.example` contains placeholders only.
- JWT and password handling use existing Spring Security/BCrypt implementations.
- Public APIs do not expose JPA entities directly; controllers use response records.
- AI context is currently accepted as an unrestricted request object and must be constrained to authorized backend-derived context.
- The AI assistant and forecast endpoints should use request timeouts and service error handling consistently.

### Database findings
- One Flyway migration defines core entities and constraints.
- InnoDB, decimal precision, indexes, timestamps, and stock checks are present.
- Purchase and sales operations use pessimistic locking.
- No separate migration version has yet been added.
- Applying schema changes to an existing database must use a new migration, not edits to V1.

### Integration findings
- Docker Compose uses internal service names for backend-to-AI communication.
- Frontend API routing is configured with `VITE_API_URL`.
- Nginx configuration must be reviewed after folder standardization.
- There are duplicate source copies; the root project copy should be standardized before further implementation.

## Phase checklist
- [done] Phase 1: Audit
- [done] Phase 2: Standardize root structure
- [done] Phase 3: Database migrations
- [done] Phase 4: Backend role and AI gateway updates
- [done] Phase 5: Frontend AI and stock movement pages
- [done] Phase 6: Python deterministic and trend forecasts
- [done] Phase 7: Ollama/rules-only assistant fallback
- [done] Phase 8: Frontend and AI integration
- [done] Phase 9: Docker configuration paths
- [done] Phase 10: Source validation and focused tests
- [done] Phase 11: API and AI documentation

## Verified results
- Frontend: 2 Vitest tests passed.
- Frontend: TypeScript and Vite production build passed after standardization.
- Backend: Maven compilation and 2 inventory invariant tests passed.
- AI service: 5 FastAPI tests passed.
- Docker Compose: `docker compose config --services` succeeded with placeholder environment values.

## Remaining runtime verification
- Live Docker/MySQL startup was not claimed.
- Real MySQL migration and concurrent transaction tests require a running database.
- Docker Desktop and Ollama runtime availability must be checked by the operator.

## Phase 2 and 3 result

### Phase 2 — structure
- Confirmed the sole frontend source directory is `frontend/`.
- Confirmed the sole backend source directory is `backend/`.
- Confirmed the sole AI source directory is `ai-service/`.
- Removed the stale nested `frontend/docker-compose.yml`; only the root Compose file remains.
- Updated root environment documentation to include the internal AI URL.

### Phase 3 — database
- Verified runtime migration `V1__core_schema.sql` exactly matches `database/migrations/V1__core_schema.sql`.
- Verified runtime migration `V2__role_normalization.sql` exactly matches `database/migrations/V2__role_normalization.sql`.
- Added Docker and manual MySQL setup instructions to [database/README.md](/C:/Users/RAJ%20KARAN/OneDrive/Desktop/StockPilot/database/README.md).
- Updated the ER diagram to include `roles` and `user_roles`.
- Confirmed the Docker Compose MySQL volume, health check, backend dependency, and internal database URL.
- Successfully rendered the complete Compose model with placeholder environment values.
- Backend Maven compilation and two baseline tests passed.
- Live MySQL/Flyway execution could not run because the Docker Desktop Linux engine daemon is not available.

Phase 2 and Phase 3 are complete. Phase 4 has not been started.

## Phase 2–4 continuation result

### Phase 2
- Confirmed `frontend/`, `backend/`, `database/`, `docs/`, and `ai-service/` are present.
- Removed the stale nested frontend Compose file.
- Confirmed the root Compose file is the sole Docker Compose configuration.

### Phase 3
- V1 migration copies are synchronized.
- V2 migration copies are synchronized.
- Added V3 invoice-line migration and synchronized both copies.
- ER diagram includes roles, user roles, and invoice items.
- Live Docker/MySQL initialization could not run because Docker Desktop's Linux engine was unavailable and local MySQL root credentials were not available.

### Phase 4
- Added stock-movement search.
- Added purchase/sales/invoice/category/product/supplier/customer/user detail endpoints.
- Added category and stock-movement search support.
- Added user update and activate/deactivate operations.
- Added purchase receipt state guards.
- Added direct stock invariant guards for zero/negative receipt and adjustment operations.
- Added role normalization and invoice item snapshot support.
- Fixed demo seeding configuration in `application.yml`.
- Added purchase partial receipt and stock invariant tests.

### Modified or created files
- `backend/src/main/resources/application.yml`
- `backend/src/main/resources/db/migration/V3__invoice_items.sql`
- `database/migrations/V3__invoice_items.sql`
- `database/diagrams/er-model.mmd`
- `backend/src/main/java/com/stockpilot/catalog/Product.java`
- `backend/src/main/java/com/stockpilot/catalog/ProductService.java`
- `backend/src/main/java/com/stockpilot/catalog/ProductController.java`
- `backend/src/main/java/com/stockpilot/catalog/CategoryController.java`
- `backend/src/main/java/com/stockpilot/catalog/CategoryRepository.java`
- `backend/src/main/java/com/stockpilot/contact/ContactController.java`
- `backend/src/main/java/com/stockpilot/orders/OrderController.java`
- `backend/src/main/java/com/stockpilot/orders/OrderService.java`
- `backend/src/main/java/com/stockpilot/inventory/InventoryController.java`
- `backend/src/main/java/com/stockpilot/inventory/InventoryService.java`
- `backend/src/main/java/com/stockpilot/inventory/StockMovementRepository.java`
- `backend/src/main/java/com/stockpilot/invoice/Invoice.java`
- `backend/src/main/java/com/stockpilot/invoice/InvoiceItem.java`
- `backend/src/main/java/com/stockpilot/invoice/InvoiceController.java`
- `backend/src/main/java/com/stockpilot/invoice/InvoiceService.java`
- `backend/src/main/java/com/stockpilot/user/UserEntity.java`
- `backend/src/main/java/com/stockpilot/user/UserController.java`
- `backend/src/test/java/com/stockpilot/catalog/ProductInvariantTest.java`
- `backend/src/test/java/com/stockpilot/orders/PurchaseOrderItemTest.java`

### Test results
- Maven backend compilation succeeded.
- 5 backend tests passed, 0 failures.
- V1, V2, and V3 migration pairs have identical SHA-256 hashes.
- Docker Compose service graph rendered successfully.

### Remaining issues
- Live Flyway execution and MySQL schema validation require Docker Desktop or valid local MySQL credentials.
- Controller/security integration tests and concurrent-stock integration tests are not yet present.
- Frontend and AI redevelopments were intentionally not started.

## Phase 5 frontend completion result

### Completed
- Added create, edit, details, deactivate, search, sorting, pagination and confirmation handling to the reusable catalogue/contact/user CRUD page.
- Replaced the Reports placeholder with live dashboard and summary API data.
- Replaced the Audit Logs placeholder with a paginated, searchable server-backed view.
- Added product detail, sorting and pagination controls.
- Added order detail, status filtering, search and pagination controls.
- Added invoice detail, search and pagination controls.
- Added notification search, status filtering, pagination and confirmation before resolution.
- Added stock-movement search and type filtering.
- Added active/inactive user controls.
- Connected global product search to the Products route.
- Connected the help card to Settings.

### Test results
- Frontend Vitest: 2 tests passed.
- Frontend TypeScript compilation: passed.
- Frontend Vite production build: passed.
