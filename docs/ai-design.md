# AI / ML design

StockPilot uses a hybrid design: a Python FastAPI sidecar performs demand forecasting with scikit-learn LinearRegression blended with a recent moving average; an optional Ollama model provides natural-language explanations using database context assembled by the authenticated Spring Boot backend.

The forecast endpoint returns a per-day forecast, expected horizon demand, a lead-time reorder point, and a suggested quantity based on available stock (`on_hand - reserved`). Predictions are advisory, clamped at zero, and should be validated against seasonality, promotions and supplier lead times.

The assistant falls back to a deterministic database-backed summary if the sidecar is unconfigured or unavailable. It never executes SQL or changes stock. Only the Spring Boot backend can reach the AI service in Compose; both services require the same `AI_SERVICE_TOKEN`, and the sidecar itself has no database connection.

## Endpoints
- `GET /health`
- `POST /forecast`
- `POST /assistant`

Spring Boot exposes authenticated proxy routes at `/api/v1/ai/forecast` and `/api/v1/ai/assistant`.
