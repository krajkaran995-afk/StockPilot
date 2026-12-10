# Railway production deployment

## Live services

Environment: `production`  
Source repository: `krajkaran995-afk/StockPilot`  
Branch: `main`

| Railway service | Root directory | Dockerfile | Health check |
|---|---|---|---|
| StockPilot Frontend | `/frontend` | `/frontend/Dockerfile` | `/` |
| StockPilot Backend | `/backend` | default Dockerfile in root directory | `/actuator/health` |
| StockPilot AI | `/ai-service` | `/ai-service/Dockerfile` | `/health` |
| MySQL | Railway MySQL template | `mysql:9` | Railway database deployment health |

The backend Dockerfile uses the Eclipse Temurin Java 25 image and the checked-in Maven Wrapper. It deliberately avoids a Maven image tag that was unavailable from Docker Hub. The backend service must use the `/backend` root directory so that `.mvn/`, `mvnw`, `pom.xml`, and `src/` are within the build context. Leave the Railway start command blank so the Docker image's Java entrypoint is used.

## Public URLs

- Frontend: https://stockpilot-frontend-production-be802c47.up.railway.app
- Backend API: https://stockpilot-backend-production-29aeae4e.up.railway.app
- Backend health: https://stockpilot-backend-production-29aeae4e.up.railway.app/actuator/health

The AI service is private-only at `http://stockpilot-ai.railway.internal:8090`. Do not expose it publicly unless a separate public API is explicitly required.

## Required variables

Configure these as Railway service variables; never commit their values.

### Backend

- `DB_URL`: JDBC URL built from the MySQL service's private host, port and database name.
- `DB_USERNAME`, `DB_PASSWORD`: reference the MySQL service's user and password variables.
- `JWT_SECRET`: high-entropy secret (at least 32 random bytes).
- `SERVER_PORT=8080`
- `FRONTEND_ORIGIN`: the public frontend origin, with no trailing path.
- `AI_SERVICE_URL=http://stockpilot-ai.railway.internal:8090`
- `SEED_ADMIN_EMAIL`, `SEED_ADMIN_PASSWORD`, `SEED_ADMIN_NAME`: one-time initial administrator seed settings.
- `APP_SEED_DEMO=false`: keep sample/demo data disabled in production unless deliberately requested.

### Frontend

- `VITE_API_URL=https://stockpilot-backend-production-29aeae4e.up.railway.app/api/v1`
- `PORT=80`

Vite reads `VITE_*` variables during the frontend build; changes require a new frontend build/deployment.

### AI service

- `PORT=8090`

Keep the AI service on the private Railway network. Ollama is optional; without it the application should use its deterministic fallback.

## Database and migrations

Railway MySQL uses a persistent volume at `/var/lib/mysql`. The production database is independent from the developer's local MySQL database. It was newly provisioned and migrations V1 through V8 were applied by Flyway at first backend startup. No local development records were copied into it.

The deployed engine reports MySQL 9.7. Flyway issued a compatibility warning because its tested support range is older than that engine, although all eight migrations completed successfully. Recheck Flyway compatibility before a MySQL engine upgrade or before introducing new migrations. Do not delete the Railway database volume as part of routine redeployment.

## Deployment and smoke-test checklist

1. Push changes to `main`; confirm Railway deploys each service from the intended repository and directory.
2. Confirm all four Railway services are online and have one running replica.
3. Verify `/actuator/health` returns `UP`.
4. Verify `/health` on the private AI service through the backend or Railway service health check.
5. Open the frontend URL and test sign-in using the administrator seed credentials stored in Railway variables.
6. Create or invite the Manager, Inventory Staff and Sales Staff test accounts; verify each user's permissions against the RBAC acceptance matrix.
7. Smoke-test product/inventory, supplier, customer, purchasing, sales, invoice/payment, reporting, notifications and audit workflows using non-production test data.
8. Verify frontend API calls use the public backend URL, not localhost, and that CORS permits only the deployed frontend origin.
9. Review Railway deployment logs and database backups before accepting a production release.

## Current verification snapshot

On 11 December 2026 the backend test suite completed with 44 passing tests and no failures. The frontend production image built successfully, all Railway services reached successful deployment/health states, and the production Flyway history reached V8. The project owner reported that all four roles work in local testing. A full interactive browser smoke test against production still needs to be completed; do not interpret passing unit tests and health checks as proof that every production CRUD workflow has been exercised.

The administrator seed email configured for production is `admin@stockpilot.app`. Its password is stored as a Railway secret variable and is intentionally not documented here. Change it after first sign-in and do not send it through source control.
