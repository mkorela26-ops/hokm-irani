from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_health():
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] == "ok"


def test_ai_status_is_honest_about_model_connection():
    response = client.get("/api/v1/ai/status")
    assert response.status_code == 200
    assert response.json()["model_connected"] is False


def test_advertising_requires_human_approval():
    response = client.post(
        "/api/v1/ai/assist",
        json={"task": "advertising", "prompt": "Draft a proposal"},
    )
    assert response.status_code == 200
    assert response.json()["requires_human_approval"] is True
    assert response.json()["fallback"] is True
