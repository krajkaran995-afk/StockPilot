# Testing guide

## Frontend
From `frontend/`: `npm ci`, `npm test`, `npm run build`.

## Backend
From `backend/`: `mvn test` (requires a compatible JDK and Maven).

## AI service
From `ai-service/`: `python -m pip install -r requirements-dev.txt` then `python -m pytest tests`.

## Full-stack acceptance
1. Start Docker Desktop and verify `docker info`.
2. Copy `.env.example` to `.env` and replace every placeholder, including `AI_SERVICE_TOKEN`, with unique local secrets.
3. Run `docker compose config` to validate interpolation.
4. Run `docker compose up --build`.
5. Check `/actuator/health`, `/health` (AI), login, product CRUD, purchase receipt, sales confirmation/fulfilment and invoice generation. Compose runs Spring with the `prod` profile and keeps the AI service internal to the Compose network.
6. Test the AI forecast with representative daily sales and compare its output to a manually calculated baseline.
7. Verify stock cannot become negative under repeated/concurrent sales attempts.

The root `.github/workflows/ci.yml` runs frontend tests/build, backend verification and AI service tests. CI does not replace live MySQL, authenticated API, browser, or deployment acceptance checks.
