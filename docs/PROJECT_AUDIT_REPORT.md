# StockPilot Project Audit Report

Audit date: 2026-12-08

## Scope and audit rules

This was a technical, read-only audit of the existing workspace. No application source, migration, configuration, dependency, or seed file was modified. The report itself was the only file created.

No implementation result is marked PASS solely because a file exists. PASS results below require successful execution or direct static verification of the relevant behavior.

## Executive summary

| Area | Overall status |
|---|---|
| Project structure | PARTIAL |
| Frontend | PARTIAL |
| Backend | PARTIAL |
| Database | PARTIAL |
| Business logic | PARTIAL |
| AI/ML | PARTIAL |
| Security | PARTIAL |
| Docker | PARTIAL |
| Integration | NOT TESTED |

The source compiles and focused unit tests pass, but runtime integration with MySQL, Docker, the browser application, and backend-AI networking was not executed. The principal remaining gap is that static implementation does not establish a verified end-to-end application.

## Detailed audit results

| Component | Status | Evidence | Command executed | Error details | Required fix |
|---|---|---|---|---|---|
| Root project structure | PASS | Root contains `frontend/`, `backend/`, `database/`, `docs/`, and `ai-service/`. Only one root `docker-compose.yml` was found. | `Get-ChildItem -LiteralPath ... -Recurse -Filter docker-compose.yml -File` | None | None structural; retain this layout. |
| Frontend build | PASS | `npm run build` completed; TypeScript compilation and Vite production bundling succeeded. | `cd frontend && npm run build` | Rollup emitted dependency pure-comment warnings from Zod, but build completed. | No build fix required for those warnings. |
| Frontend tests | PARTIAL | Vitest ran 1 test file and 2 route/auth tests passed. Tests do not cover CRUD, API mutations, role restrictions, or responsive behavior. | `cd frontend && npm test` | None | Add CRUD, validation, mutation, role-routing, loading/error/empty-state, and integration tests. |
| Frontend navigation | PARTIAL | All declared React routes correspond to route components. Sidebar links work for authenticated users, but settings is visible to roles for which the backend returns 403; user route is hidden but can be reached directly. | Static route/Nav scan plus route grep | No runtime navigation test was possible without a running backend/browser. | Add frontend role guards and route-level authorization, especially for `/settings`, `/users`, and `/audit-logs`. |
| Frontend Products | PARTIAL | API create, update, deactivate, search, sorting, detail, loading/error/empty and pagination exist. | Static code inspection plus `npm run build` | Not runtime-tested against backend. | Validate the SKU uniqueness and edit payload against live API; add test coverage. |
| Frontend Categories | PARTIAL | Create, edit, details, deactivate, search and pagination are implemented through the reusable CRUD page. | Static code inspection plus build | Backend category deactivation has no restore; runtime CRUD not tested. | Add explicit tests and consider restore/reactivate behavior if required. |
| Frontend Suppliers | PARTIAL | Create, edit, details, deactivate, search and pagination are implemented. | Static code inspection plus build | Runtime API not tested. | Add controller/page integration tests. |
| Frontend Customers | PARTIAL | Create, edit, details, deactivate, search and pagination are implemented. | Static code inspection plus build | Runtime API not tested. | Add controller/page integration tests. |
| Frontend Inventory | PARTIAL | Adjust stock, stock list and movement history are API-backed. | Static code inspection plus build | No browser or API runtime test. | Add adjustment confirmation/loading/error tests and movement filters. |
| Frontend Purchase Orders | PARTIAL | Create, submit, cancel, partial receive, details, search and status filter exist. No draft edit operation exists. | Static code inspection plus build | Runtime workflow not tested. | Add backend PUT/edit or explicitly limit UI behavior; test partial receipt and cancel rules. |
| Frontend Sales Orders | PARTIAL | Create, confirm, fulfil, cancel, details, search and status filter exist. No edit operation exists. | Static code inspection plus build | Runtime workflow not tested. | Add or document edit behavior; test overselling and fulfilment UI. |
| Frontend Invoices | PARTIAL | Create for fulfilled order, details, PDF download, search and pagination exist. | Static code inspection plus build | Runtime PDF generation/download not tested. | Add invoice detail item rendering and integration tests. |
| Frontend Reports | PARTIAL | Dashboard and summary endpoints are queried and date range is exposed. | Static code inspection plus build | No backend runtime data. | Add report-specific tests and validate date/metric calculations against MySQL. |
| Frontend Notifications | PARTIAL | List, resolve, search, status filter and pagination are implemented. | Static code inspection plus build | Resolve is role-protected and runtime not tested. | Add API/test coverage for role restrictions and resolve behavior. |
| Frontend Users | PARTIAL | List, create, details, edit, deactivate and activate exist. User search is sent to backend but backend user listing does not implement search filtering. | Static code inspection plus build | No runtime API test. | Implement server-side user search/sort and full role tests. |
| Frontend Audit Logs | PARTIAL | Paginated API-backed view exists; client-side search filters the current page only. | Static code inspection plus build | Runtime backend not tested. | Implement server-side audit filtering or document current-page behavior. |
| Frontend Settings | PARTIAL | Read-only runtime settings API exists. | Static code inspection plus build | Settings endpoint is ADMIN-only and settings route is visible to non-admin users. | Add role guard or hide the route for non-admin users. |
| Frontend hardcoded/mock data | PASS | No mock product/customer/order arrays were found in React source. Dashboard and catalogue modules query Spring APIs. Demo seeder is opt-in backend seed data. | `rg TODO|FIXME|mock|dummy|hardcod` and route/source inspection | Demo data is explicitly fictional and guarded by `APP_SEED_DEMO=false` default; frontend has no mock business dataset. | Keep demo data clearly labeled and opt-in. |
| Frontend visible button audit | PARTIAL | Core buttons invoke navigation, forms, mutations or confirmations. No static mock action was found. | Static `button` scan plus build | Browser click testing was not executed. | Automate route and button interaction tests. |
| Backend Maven tests | PASS | Maven test phase compiled 57+ sources and ran 5 tests with 0 failures. | `mvn -B -f backend/pom.xml test` | None | Increase coverage substantially. |
| Backend Maven package | PASS | Maven package produced `backend/target/stockpilot-api-1.0.0.jar`. | `mvn -B -f backend/pom.xml package` | None | Add integration profile/test lifecycle configuration. |
| REST endpoint coverage | PARTIAL | Controllers expose auth, catalogue, contact, inventory, orders, invoices, reports, notifications, users, audit and settings endpoints. | Static endpoint grep | No live HTTP request verification. | Add Controller/MockMvc tests and a running API smoke suite. |
| Missing order/invoice CRUD endpoints | PARTIAL | Orders and invoices support create/list/details and workflow transitions; no order/invoice update/delete APIs exist. | Static controller scan | This may be intentional for state-machine records, but requirement completeness is not demonstrated. | Either implement administrative corrections with audited/validated rules or document immutable order/invoice behavior. |
| JWT authentication | PARTIAL | Login endpoint authenticates, issues signed JWT, and JWT filter restores active-user context. | Static source inspection; Maven build | Runtime login/JWT verification not executed. | Add login, expired-token, invalid-token, inactive-user and denied-request integration tests. |
| BCrypt password hashing | PASS | Initial admin and user creation use `BCryptPasswordEncoder(12)`. | Static source inspection | Runtime seed/login not executed. | Add password upgrade/validation tests if future compatibility is needed. |
| Role authorization | PARTIAL | Method security is enabled and controllers use role checks. Settings is ADMIN-only; direct `/users` and `/settings` route handling is not frontend guarded. | Static source and route inspection | No Spring Security HTTP test or browser role test. | Add frontend route guards and Spring MockMvc/security tests for every role. |
| CORS | PARTIAL | CORS allows only configured `FRONTEND_ORIGIN`, required methods and headers. | Static source inspection | Runtime preflight not tested. | Add CORS integration tests and deploy behind known origin/TLS. |
| Exception handling | PARTIAL | ProblemDetails cover validation, illegal state/argument, integrity violations, bad credentials and response exceptions. | Static source inspection | No handler for unexpected exceptions or AI `RestClientException` timeout behavior was separately runtime-tested. | Add fallback handler and AI timeout/status mapping tests. |
| Inventory stock invariants | PARTIAL | Product reserve, fulfil, release, adjust and receive methods enforce available-stock and reservation checks. | Unit test suite and static source | Tests cover reservation/fulfilment, release, adjustments and purchase item receipts, but not concurrent database transactions. | Add MySQL Testcontainers and concurrent confirmation/receipt tests. |
| Overselling prevention | PARTIAL | Confirmation locks order and products and calls `reserve`, which rejects insufficient available stock. | Static source plus invariant unit test | No concurrent runtime test. | Execute simultaneous sales confirmations against MySQL/Testcontainers. |
| Purchase receipt | PARTIAL | Receipt is transactional and uses order/product pessimistic locks, partial quantities and receipt ledger entries. | Static source plus `PurchaseOrderItemTest` | Duplicate/excess receipt and live rollback behavior not runtime tested. | Add repository/service integration tests. |
| Sales confirmation/fulfilment/cancellation | PARTIAL | State transitions and reservation/release/fulfilment stock movements are implemented. | Static source inspection | No runtime state-transition tests or database transaction test. | Add integration tests for every transition and rollback. |
| Stock movement ledger | PARTIAL | Movement repository records RECEIPT, RESERVATION, RELEASE, SALE and ADJUSTMENT entries. | Static source plus unit tests | Runtime persistence/append-only enforcement not tested. | Add repository integration tests and database immutability/versioning policy if required. |
| Database migration V1 | PARTIAL | V1 defines core tables, foreign keys, indexes and stock constraints. | Static SQL inspection plus migration hash comparison | Flyway/MySQL initialization was not executed. | Run Flyway against disposable MySQL 8.4 and compare Hibernate validation. |
| Database migration V2 | PARTIAL | V2 migrates `INVENTORY_MANAGER` to `INVENTORY_STAFF`, adds roles and user_roles, and seeds role rows. | Static SQL inspection plus hash comparison | Runtime migration not executed. | Test upgrade from V1 with existing users and verify no duplicate role assignments. |
| Database migration V3 | PARTIAL | V3 adds invoice items, constraints, indexes and backfills existing invoices. | Static SQL inspection plus hash comparison | Runtime migration/backfill not executed. | Run on a disposable populated V1/V2 database. |
| Migration synchronization | PASS | Runtime and database-review V1/V2/V3 migration files have identical SHA-256 hashes. | `Get-FileHash` for all migration pairs | None | Continue identical copies for every future migration. |
| Database ER diagram | PARTIAL | ER diagram includes core entities, roles, user_roles and invoice_items. | Static Mermaid inspection | Entity-to-diagram consistency is not runtime/database validated. | Generate or verify DDL against a live MySQL schema. |
| Foreign keys/indexes/constraints | PARTIAL | V1/V2/V3 include foreign keys and indexes; stock and quantity checks are present. | Static SQL inspection | MySQL initialization not executed. | Run real MySQL DDL and validate Hibernate `ddl-auto=validate`. |
| MySQL runtime | NOT TESTED | Local MySQL service was listening on 3306, but no usable root credentials/client login were available. | `mysql`/TCP and named-pipe probes | `ERROR 1045 (28000): Access denied for user 'root'@'localhost'` | Provide disposable credentials or start Docker MySQL. |
| Flyway runtime | NOT TESTED | Migration files are present but Flyway startup was not executed. | Backend startup not run | No database credentials and no Docker engine. | Run backend with disposable MySQL and inspect Flyway history/schema. |
| Seed data | PARTIAL | Demo seeder is opt-in and administrator seeder requires environment credentials. SQL seed file contains only a fictional category insert. | Static source inspection | Seed initialization not runtime tested. | Test fresh/second-run seed behavior and validate `.test` fictional data. |
| AI FastAPI health and tests | PASS | 5 FastAPI tests passed for health, forecast, fallback, insufficient history and invalid request. | `cd ai-service && python -m pytest -q` | One Starlette deprecation warning; no runtime failure. | Add more forecasting, Ollama, timeout and malformed-context tests. |
| AI forecasting | PARTIAL | Deterministic baseline is explicit under three observations; linear-trend/recent-average is used otherwise. | Unit test execution plus source inspection | Tests use synthetic values and do not prove real historical integration. | Wire backend sales history/product inventory into forecast requests. |
| Real historical sales integration | FAIL | No backend service converts fulfilled sales history to AI `history` arrays. The AI endpoint accepts caller-supplied history and stock values. | Static source/endpoint grep | Frontend AI page sends assistant context but no real forecast history request. | Add an authorized backend forecast-data service and endpoint from sales_movements/order data. |
| LLM/Ollama fallback | PARTIAL | Ollama mode, rules-only fallback and HTTP exception fallback are implemented. | Static source plus fallback unit test | Ollama unavailable and live Ollama request not tested. | Add Ollama timeout/fallback tests and an accessible Ollama health signal. |
| AI frontend connection | PARTIAL | AI Assistant calls `/ai/assistant` through Spring. No UI call exists to `/ai/forecast` or product-specific forecast cards. | Static route/source inspection | Runtime endpoint unavailable. | Add forecast UI, product selector and backend-generated forecast context. |
| AI backend gateway timeout | FAIL | `AiController` uses RestClient but no configured connect/read timeout or frontend result timeout. | Static source inspection | An unavailable AI service can leave proxy calls hanging according to RestClient defaults. | Configure bounded RestClient timeouts and map 502/503 responses consistently. |
| AI context authorization | FAIL | `/api/v1/ai/assistant` accepts a caller-provided `context` map. There is no backend query/allowlist enforcing the data source or authorization scope. | Static controller/source inspection | Authenticated callers can supply arbitrary JSON context. | Build context server-side from authorized dashboard/product/report services; remove/allowlist caller context. |
| Password and secret handling | PARTIAL | Secrets are environment variables, `.env` is ignored, example values are placeholders, no real secret was found in inspected source. | `.gitignore`, `.env.example`, secret-pattern grep | Root Docker startup requires explicit secrets, but no secret strength/startup validation test. | Add startup validation for secret length and ensure no generated `.env` is committed. |
| JWT secret handling | PARTIAL | JWT key is HMAC-derived from environment secret and tokens contain role/subject/expiry. | Static source and package build | Secret strength not runtime-validated; no denylist or revocation. | Enforce minimum secret entropy/length and document token lifecycle/revocation limitations. |
| Frontend token handling | PARTIAL | Token and user are held in localStorage and attached by Axios interceptor. 401 clears and redirects. | Static source inspection | XSS exposure risk inherent in localStorage; runtime not tested. | Prefer secure HTTP-only cookies for production or harden CSP/XSS protections. |
| Docker Compose static configuration | PASS | Compose parsed and resolved with placeholders; four services, internal network, MySQL volume, dependencies and health checks are defined. | `docker compose config` | No Docker daemon. | None static; next runtime verification is required. |
| Docker daemon/runtime | NOT TESTED | Docker client exists, but Linux engine pipe was unavailable. | `docker version` | `failed to connect to dockerDesktopLinuxEngine` | Start Docker Desktop/Linux engine and run Compose. |
| Docker build contexts | PASS | AI context is `./ai-service`, backend context is `.`, frontend context is `./frontend`, and Dockerfiles use paths beneath each context. | Static file/Compose inspection plus `docker compose config` | Builds were not run. | Add Docker build smoke commands once daemon is available. |
| Docker service networking | PARTIAL | Backend uses `http://ai-service:8090`; backend DB URL uses `mysql:3306`; frontend browser uses host-published backend URL. | Static Compose/source inspection | Container networking not runtime-tested. | Run Compose and validate DNS/service health. |
| Docker health checks | PARTIAL | MySQL, backend, AI and frontend health checks are configured. | Static Compose/Dockerfile inspection | Health checks were not executed. | Start Compose and inspect `docker compose ps`. |
| MySQL persistence | PARTIAL | Named `stockpilot_mysql` volume and MySQL health check are configured. | Static Compose inspection | Persistence/restart was not tested. | Run start/stop/restart and verify retained data. |
| Frontend-backend integration | NOT TESTED | Axios base URL and API routes align visually, but no running backend. | Port probe + static route inspection | Ports 5173 and 8080 had no listeners. | Start backend/MySQL and run API/Browser smoke suite. |
| Backend-MySQL integration | NOT TESTED | JDBC URL and credentials are configured for MySQL service. | Static inspection | Docker daemon unavailable; local root credentials denied. | Start disposable MySQL and run Flyway/Hibernate startup. |
| Backend-AI integration | NOT TESTED | `AI_SERVICE_URL` is `http://ai-service:8090` in Compose and backend RestClient uses it. | Static inspection plus AI unit tests | Docker/AI/backend services were not running together. | Start all services and call `/api/v1/ai/assistant` and forecast. |
| Frontend-AI integration | NOT TESTED | `/ai/assistant` is used by the React page. | Static route/API inspection | Browser and backend were not running. | Exercise the assistant page and service fallback/timeout states. |

## Findings by severity

### Critical

1. Runtime database, Docker, backend, frontend and AI integrations were not executed. No claim of an end-to-end working application is supported.
2. Real historical sales forecasting is not implemented. Forecast data is caller-supplied rather than generated from sales data.
3. AI assistant context is caller-supplied and not constrained to server-authorized business data.
4. AI gateway lacks bounded timeout configuration.

### High

1. Frontend role guards are incomplete. `/settings`, `/users`, and `/audit-logs` direct routes need route-level protection aligned with backend roles.
2. No MySQL-backed integration/concurrency tests prove overselling, cancellation, partial receipts or transaction rollback.
3. Missing server-side search for users and current-page-only audit search reduce CRUD completeness.
4. Order and invoice edit/delete semantics are not implemented and are not clearly documented.

### Medium

1. Frontend test coverage is limited to unauthenticated/login-route behavior.
2. Audit log and notification searches are not fully server-side.
3. JWT denylisting/revocation is absent; stateless JWT behavior should be documented.
4. Unexpected backend exceptions need a consistent problem-details fallback.

## Prioritized remaining tasks

1. Provide/start disposable MySQL 8.4 and Docker Desktop, then run the complete Compose stack.
2. Run Flyway V1-V3 and Hibernate validation against real MySQL; verify schema/foreign keys/indexes/backfill.
3. Add MySQL Testcontainers or local integration tests for concurrent sales, overselling, cancellation, partial receipts and rollback.
4. Implement backend-authorized real-sales history retrieval and forecast request generation.
5. Add AI gateway timeout/retry and 502/503 error handling; remove caller-supplied AI context or allowlist it strictly.
6. Add frontend route guards and role-based visibility for settings, users and audit logs.
7. Add MockMvc security/controller tests for every role and endpoint.
8. Add frontend CRUD and workflow integration tests with a running backend.
9. Implement server-side user and audit search, plus sorting/pagination consistently.
10. Clarify whether orders/invoices require edit/delete; if required, implement audited state-safe endpoints.
11. Start all services and execute browser/API smoke tests against 5173, 8080 and 8090.
12. Verify Docker health checks, persistence after restart, CORS, JWT login and PDF download.
