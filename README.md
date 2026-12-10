# StockPilot — Smart Inventory & Order Management

StockPilot is a React + TypeScript application backed by Spring Boot and MySQL for product catalogue, inventory, purchasing, sales, invoices, reporting and audit workflows. The optional FastAPI AI service provides ML-based demand forecasts and an Ollama-powered assistant.

## Repository layout

- `frontend/` — React 18, TypeScript, Vite, React Router, TanStack Query, Axios, Recharts and Lucide.
- `backend/` — Java 25 / Spring Boot 3.5 REST API, including runtime Flyway migrations.
- `ai-service/` — Python 3.12 / FastAPI forecasting and assistant service.
- `database/` — migration review copy, database notes and ER diagram.
- `docs/` — architecture, AI design, deployment and testing notes.

## Requirements

Docker Desktop with the WSL 2 backend, Docker Compose, and a Windows/WSL environment with virtualization enabled. For manual development: Node.js 22, Java 25, Maven, Python 3.12, and MySQL.

## Docker setup

1. Copy `.env.example` to `.env` at the repository root.
2. Set unique `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`, a strong `JWT_SECRET` (at least 32 random bytes), `SEED_ADMIN_EMAIL`, and `SEED_ADMIN_PASSWORD` (at least 12 characters).
3. Optional: set `OLLAMA_BASE_URL` to a reachable Ollama API endpoint and `OLLAMA_MODEL` to an installed model. Leave blank for deterministic fallback.
4. Run `docker compose config` and inspect the rendered configuration for missing values.
5. Run `docker compose up --build`.
6. Open http://localhost:5173. API health: http://localhost:8080/actuator/health. AI health: http://localhost:8090/health.

Use `docker compose down` to stop services while preserving MySQL data. Avoid `docker compose down -v` unless you intend to delete the database volume.

## Manual development

- Frontend: `cd frontend && npm ci && npm run dev`
- Backend: `cd backend && mvn spring-boot:run` (set DB/JWT/admin environment variables first)
- AI service: `cd ai-service && python -m pip install -r requirements.txt && uvicorn app.main:app --reload --port 8090`

## Production deployment (Railway)

The production environment is hosted on Railway. The services are deployed from the `main` branch of this repository:

| Service | Production URL / endpoint |
|---|---|
| React frontend | https://stockpilot-frontend-production-be802c47.up.railway.app |
| Spring Boot API | https://stockpilot-backend-production-29aeae4e.up.railway.app |
| API health | https://stockpilot-backend-production-29aeae4e.up.railway.app/actuator/health |
| FastAPI AI service | Private endpoint: `http://stockpilot-ai.railway.internal:8090` |
| MySQL | Private Railway network; persistent volume mounted at `/var/lib/mysql` |

Railway build configuration uses `frontend/Dockerfile`, `backend/Dockerfile` and `ai-service/Dockerfile` with each corresponding directory as its service root. The frontend receives `VITE_API_URL` as a Docker build argument. The backend receives database credentials by Railway variable references, plus `JWT_SECRET`, `FRONTEND_ORIGIN`, `AI_SERVICE_URL` and admin seed settings. Do not add production secret values to this repository.

The production MySQL instance is a new Railway database with persistent storage. Flyway applied migrations V1–V8 successfully on first backend startup. **Local development data was not copied to production**; product/customer/order test data from the local MySQL instance must be imported separately through a deliberate, reviewed migration or seed process if required.

Railway auto-deploys services from the repository's `main` branch. After changing frontend environment variables used by Vite, rebuild the frontend because Vite variables are embedded in the static bundle at build time.

See [docs/deployment-railway.md](docs/deployment-railway.md) for service settings, verification and operational notes.

## Existing application detail

See [frontend/README.md](frontend/README.md) for the original feature inventory, API workflow notes and known limitations. See [docs/architecture.md](docs/architecture.md), [docs/ai-design.md](docs/ai-design.md), [database/README.md](database/README.md) and [docs/testing-guide.md](docs/testing-guide.md).

## Security

`.env` is excluded from version control. Rotate any credentials that may have been shared or committed. Never commit secrets, database dumps or real customer data. Keep production credentials in Railway variables, not in GitHub. The AI assistant is advisory and does not execute SQL or mutate inventory.

## Verification status

- Backend unit tests: 44 passed, 0 failures, 0 errors, 0 skipped.
- Railway production: frontend, backend, AI service and MySQL each reached a successful deployment/health state.
- Flyway: all 8 production migrations applied successfully.
- Local functional testing of the four application roles was reported successful by the project owner.
- Production authentication and every CRUD/workflow should still be smoke-tested in the live browser after deployment. See `frontend/README.md` for known feature limitations; category, supplier, customer, user and report screens should be checked against their acceptance criteria before claiming complete CRUD coverage.

The Railway startup logs warn that the deployed MySQL 9.7 engine is newer than the current Flyway version's tested MySQL support range. The eight migrations did complete successfully, but keep the database and Flyway dependencies under review before future engine upgrades.
