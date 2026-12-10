# StockPilot — Smart Inventory & Order Management

StockPilot is a React + TypeScript application backed by Spring Boot and MySQL for product catalogue, inventory, purchasing, sales, invoices, reporting and audit workflows. An optional hybrid AI layer adds ML-based demand forecasts and an Ollama-powered assistant.

## Repository layout
- `frontend/` — React 18, TypeScript, Vite, React Router, TanStack Query, Axios, Recharts and Lucide.
- `backend/` — Java 25 / Spring Boot 3.5 REST API; `backend/ai-service/` is a Python FastAPI forecasting and assistant service.
- `database/` — migration review copy, database notes and ER diagram. Runtime Flyway migration is under backend resources.
- `docs/` — architecture, AI design and testing notes.

## Requirements
Docker Desktop with the WSL 2 backend, Docker Compose, and a Windows/WSL environment with virtualization enabled. For manual development: Node.js 22, Java 25, Maven, Python 3.12, and MySQL 8.4.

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
- AI service: `cd backend/ai-service && python -m pip install -r requirements.txt && uvicorn app.main:app --reload --port 8090`

## Existing application detail
See [frontend/README.md](frontend/README.md) for the original feature inventory, API workflow notes and known limitations. See [docs/architecture.md](docs/architecture.md), [docs/ai-design.md](docs/ai-design.md), [database/README.md](database/README.md) and [docs/testing-guide.md](docs/testing-guide.md).

## Security
`.env` is excluded from version control. Rotate any credentials that may have been shared or committed. Never commit secrets, database dumps or real customer data. The AI assistant is advisory and does not execute SQL or mutate inventory.

## Verification status
This restructuring preserves the source application and adds an isolated AI service, root-level Docker orchestration and documentation. Full Docker/MySQL end-to-end verification must be performed on a machine with a running Docker engine. Existing limitations in `frontend/README.md` remain applicable; category, supplier, customer, user and report screens should be checked against their acceptance criteria before claiming complete CRUD coverage.
