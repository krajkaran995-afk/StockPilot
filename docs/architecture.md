# Architecture

StockPilot is split into three application concerns: `frontend/` (React + TypeScript), `backend/` (Spring Boot REST API plus isolated Python AI service under `backend/ai-service/`), and `database/` (Flyway migration review copies, schema notes and ER model).

The browser calls the Spring Boot API at `/api/v1`. Spring Boot owns authentication, authorization, business rules and persistence. MySQL is the source of truth. The AI service is an advisory sidecar: it forecasts from caller-supplied history and optionally calls Ollama for natural-language explanations. It has no direct database access and cannot mutate orders or inventory.

## Services
- Frontend: React/Vite build served by Nginx on port 5173.
- API: Spring Boot on port 8080.
- Database: MySQL 8.4 on port 3306.
- AI: FastAPI on port 8090, internal API calls from Spring Boot.

## Security boundary
All `/api/v1/ai/**` routes pass through the existing authenticated Spring Security chain. LLM requests receive only explicit context supplied by the caller. Never provide credentials, arbitrary SQL, or unfiltered personal data. Recommendations require human review.
