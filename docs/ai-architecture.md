# StockPilot AI Architecture

The AI subsystem has two components:

1. A Python FastAPI service provides deterministic forecasts and an optional Ollama integration.
2. The Spring Boot backend acts as the authenticated gateway to the AI service.

The assistant is advisory only. It uses an allowlisted, backend-derived context object and cannot execute SQL or mutate stock. A human must confirm all consequential operations.

## Forecast behavior
- With fewer than three sales observations, the service returns a clearly labeled deterministic baseline.
- With enough observations, it blends linear-trend predictions with a recent-average value.
- Reorder quantities and reorder points are based on available stock, lead time, and safety stock.
- Production predictions require real historical sales; seed/demo records must not be represented as real demand.

## Ollama fallback
When `OLLAMA_BASE_URL` is empty, the assistant uses a rules-only grounded fallback. If Ollama is configured but unavailable, it returns a deterministic fallback with a warning.
