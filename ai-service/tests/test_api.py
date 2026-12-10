from fastapi.testclient import TestClient
from app.main import app
import pytest

client = TestClient(app)
TOKEN = "test-service-token"

@pytest.fixture(autouse=True)
def service_token(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_TOKEN", TOKEN)

def authenticated():
    return {"Authorization": f"Bearer {TOKEN}"}

def test_health():
    assert client.get("/health").json()["status"] == "UP"

def test_forecast_returns_nonnegative_reorder():
    payload = {"sku":"SKU-1", "history":[{"date":f"2026-01-{i:02d}","quantity":i} for i in range(1,8)], "horizon":7, "lead_time_days":5, "safety_stock":3, "on_hand":12, "reserved":2}
    result = client.post("/forecast", json=payload, headers=authenticated())
    assert result.status_code == 200
    assert result.json()["suggested_reorder_quantity"] >= 0
    assert len(result.json()["daily_forecast"]) == 7

def test_assistant_has_safe_fallback():
    result = client.post("/assistant", json={"question":"What should I reorder?", "context":{}}, headers=authenticated())
    assert result.status_code == 200
    assert "will not guess" in result.json()["answer"]

def test_insufficient_history_uses_baseline():
    payload = {"sku":"SKU-BASE","history":[{"date":"2026-01-01","quantity":4}], "horizon":7}
    result = client.post("/forecast", json=payload, headers=authenticated())
    assert result.status_code == 200
    assert result.json()["method"] == "insufficient-history deterministic baseline"
    assert result.json()["daily_forecast"] == [4.0] * 7

def test_invalid_forecast_request_is_rejected():
    result = client.post("/forecast", json={"sku":"","history":[],"horizon":0}, headers=authenticated())
    assert result.status_code == 422

def test_ai_endpoints_require_service_token():
    result = client.post("/assistant", json={"question":"What should I reorder?", "context":{}})
    assert result.status_code == 401

def test_ai_endpoints_fail_closed_without_service_configuration(monkeypatch):
    monkeypatch.delenv("AI_SERVICE_TOKEN")
    result = client.post("/forecast", json={
        "sku": "SKU-1", "history": [{"date": "2026-01-01", "quantity": 1}]
    }, headers=authenticated())
    assert result.status_code == 503
