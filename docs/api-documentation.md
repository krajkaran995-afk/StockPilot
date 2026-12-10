# StockPilot API Documentation

The REST API is served under `/api/v1`. Interactive Swagger UI is available at `/swagger-ui.html` when the backend is running.

## Authentication
- `POST /api/v1/auth/login`
- Use `Authorization: Bearer <JWT>` for protected requests.

## Resource endpoints
- `/products`, `/categories`
- `/suppliers`, `/customers`
- `/inventory/{productId}/adjustments`, `/stock-movements`
- `/purchase-orders`
- `/sales-orders`
- `/invoices`
- `/invoices/{id}/issue`, `/invoices/{id}/payments`, `/invoices/{id}/payments/{paymentId}/reverse`
- `/supplier-bills`, `/supplier-bills/{id}/payments`
- `/notifications` (results are scoped to the current user's role audience or personal recipient)
- `/reports/dashboard`, `/reports/summary`, `/reports/financial`
- `/reports/sales-analytics`, `/reports/sales-analytics/export` (CSV)
- `/users`
- `/audit-logs`
- `/settings`
- `/ai/forecast`, `/ai/assistant`

The AI assistant accepts a question only; its business context is assembled by the backend from database-backed inventory and operational metrics. Calls to the internal AI service require the shared `AI_SERVICE_TOKEN`; keep this value secret and configure the same value for the backend and AI service. The assistant returns a database-backed rules-only summary when the service token or AI service is unavailable.

Audit logs are append-only. The V8 migration makes updates and deletes fail at the database layer; the API exposes read access only to administrators.

## Pagination
Collection endpoints use Spring Data parameters:
- `page` (zero-based)
- `size`
- `sort=field,direction`

## Errors
The backend uses RFC 7807 problem details for validation, authentication, conflict, not-found, and service integration failures.
