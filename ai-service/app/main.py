from __future__ import annotations

import os
import secrets
from typing import List, Optional
import httpx
import numpy as np
from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel, Field
from sklearn.linear_model import LinearRegression

app = FastAPI(title="StockPilot AI Service", version="1.0.0", description="Demand forecasting and optional LLM-assisted inventory explanations.")

class DailySales(BaseModel):
    date: str
    quantity: float = Field(ge=0)

class ForecastRequest(BaseModel):
    sku: str = Field(min_length=1, max_length=80)
    history: List[DailySales] = Field(min_length=1, max_length=365)
    horizon: int = Field(default=7, ge=1, le=30)
    lead_time_days: int = Field(default=7, ge=1, le=90)
    safety_stock: int = Field(default=0, ge=0)
    on_hand: int = Field(default=0, ge=0)
    reserved: int = Field(default=0, ge=0)

class ForecastResponse(BaseModel):
    sku: str
    daily_forecast: List[float]
    expected_demand: float
    suggested_reorder_point: int
    suggested_reorder_quantity: int
    method: str
    explanation: str

class AskRequest(BaseModel):
    question: str = Field(min_length=3, max_length=1500)
    context: dict = Field(default_factory=dict)

def require_service_token(authorization: Optional[str] = Header(default=None)):
    token = os.getenv("AI_SERVICE_TOKEN", "").strip()
    if not token:
        raise HTTPException(status_code=503, detail="AI service authentication is not configured.")
    if authorization is None or not secrets.compare_digest(authorization, f"Bearer {token}"):
        raise HTTPException(status_code=401, detail="Invalid AI service credentials.")

@app.get("/health")
def health():
    return {"status": "UP", "service": "stockpilot-ai"}

@app.post("/forecast", response_model=ForecastResponse)
def forecast(req: ForecastRequest, _=Depends(require_service_token)):
    values = np.array([x.quantity for x in req.history], dtype=float)
    if len(values) < 3:
        recent_mean = float(np.mean(values)) if len(values) else 0.0
        predictions = np.full(req.horizon, recent_mean)
        expected = float(np.sum(predictions))
        lead_demand = recent_mean * req.lead_time_days
        reorder_point = int(np.ceil(lead_demand + req.safety_stock))
        available = max(req.on_hand - req.reserved, 0)
        suggested = max(int(np.ceil(expected + req.safety_stock - available)), 0)
        return ForecastResponse(
            sku=req.sku, daily_forecast=[round(float(v), 2) for v in predictions],
            expected_demand=round(expected, 2), suggested_reorder_point=reorder_point,
            suggested_reorder_quantity=suggested, method="insufficient-history deterministic baseline",
            explanation="Insufficient historical sales exist for a reliable model. "
                        "This baseline repeats the available average daily demand; collect at least 30 days "
                        "of sales history, inventory changes, and seasonality data before relying on forecasts."
        )
    x = np.arange(len(values)).reshape(-1, 1)
    # Use a simple trend model only when enough observations exist; clamp negative predictions.
    model = LinearRegression().fit(x, values)
    future_x = np.arange(len(values), len(values) + req.horizon).reshape(-1, 1)
    trend = np.maximum(model.predict(future_x), 0)
    recent_window = values[-min(7, len(values)): ]
    recent_mean = float(np.mean(recent_window))
    # Blend trend with recent mean to reduce sensitivity to one noisy slope.
    predictions = np.maximum((trend * 0.4) + (recent_mean * 0.6), 0)
    expected = float(np.sum(predictions))
    lead_demand = recent_mean * req.lead_time_days
    reorder_point = int(np.ceil(lead_demand + req.safety_stock))
    available = max(req.on_hand - req.reserved, 0)
    suggested = max(int(np.ceil(expected + req.safety_stock - available)), 0)
    return ForecastResponse(
        sku=req.sku, daily_forecast=[round(float(v), 2) for v in predictions],
        expected_demand=round(expected, 2), suggested_reorder_point=reorder_point,
        suggested_reorder_quantity=suggested, method="linear-trend/recent-average blend",
        explanation=f"Estimated {req.horizon}-day demand is {expected:.1f} units. The reorder point uses {req.lead_time_days} days of recent average demand plus safety stock. Validate seasonality and supplier lead times before ordering."
    )

@app.post("/assistant")
async def assistant(req: AskRequest, _=Depends(require_service_token)):
    base_url = os.getenv("OLLAMA_BASE_URL", "").strip().rstrip("/")
    model = os.getenv("OLLAMA_MODEL", "llama3.2")
    if not base_url:
        return {"mode": "rules-only", "answer": _fallback_answer(req.question, req.context), "llm_configured": False}
    prompt = ("You are StockPilot's inventory analyst. Use only the supplied JSON context. "
              "Do not invent figures, execute SQL, or claim to have changed stock or orders. "
              "For actions, recommend that a human review and confirm.\n"
              f"Context: {req.context}\nQuestion: {req.question}")
    try:
        async with httpx.AsyncClient(timeout=25.0) as client:
            response = await client.post(f"{base_url}/api/generate", json={"model": model, "prompt": prompt, "stream": False})
            response.raise_for_status()
            payload = response.json()
        return {"mode": "ollama", "answer": payload.get("response", "No response returned."), "llm_configured": True}
    except (httpx.HTTPError, ValueError) as exc:
        return {"mode": "rules-fallback", "answer": _fallback_answer(req.question, req.context), "llm_configured": True, "warning": f"LLM unavailable; deterministic fallback used ({type(exc).__name__})."}

def _fallback_answer(question: str, context: dict) -> str:
    # No fabricated metrics: explain what context was provided and what is missing.
    if context:
        return ("I can provide a grounded inventory summary from the data supplied. "
                f"Available context keys: {', '.join(sorted(context.keys()))}. "
                "For a reorder recommendation, include SKU, on-hand quantity, reserved quantity, "
                "recent daily sales, safety stock, and supplier lead time. Verify the recommendation before placing an order.")
    return ("The AI assistant is running in rules-only mode. Connect Ollama to enable natural-language "
            "summaries. No inventory data was supplied, so I will not guess stock levels or sales figures. "
            "Ask a question with relevant inventory context or use the demand-forecast endpoint.")
