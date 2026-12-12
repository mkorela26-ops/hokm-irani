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


def test_game_strategy_only_selects_a_submitted_legal_card():
    response = client.post(
        "/api/v1/game/strategy",
        json={
            "trump": "♠",
            "legal_cards": [
                {"code": "A♠", "suit": "♠", "power": 12},
                {"code": "3♥", "suit": "♥", "power": 1},
                {"code": "K♦", "suit": "♦", "power": 11},
            ],
        },
    )
    assert response.status_code == 200
    assert response.json()["selected_card"] == "3♥"
    assert response.json()["model_used"] is False


def test_game_strategy_rejects_empty_legal_cards():
    response = client.post(
        "/api/v1/game/strategy",
        json={"trump": "♠", "legal_cards": []},
    )
    assert response.status_code == 422



def test_game_strategy_rejects_duplicate_cards():
    response = client.post(
        "/api/v1/game/strategy",
        json={
            "trump": "♠",
            "legal_cards": [
                {"code": "A♠", "suit": "♠", "power": 12},
                {"code": "A♠", "suit": "♠", "power": 12},
            ],
        },
    )
    assert response.status_code == 422


def test_game_strategy_rejects_malformed_card_code():
    response = client.post(
        "/api/v1/game/strategy",
        json={
            "trump": "♠",
            "legal_cards": [
                {"code": "INVALID", "suit": "♠", "power": 12},
            ],
        },
    )
    assert response.status_code == 422



def test_game_strategy_rejects_card_identity_mismatch():
    response = client.post(
        "/api/v1/game/strategy",
        json={
            "trump": "♠",
            "legal_cards": [
                {"code": "A♠", "suit": "♥", "power": 12},
            ],
        },
    )
    assert response.status_code == 422


def test_game_strategy_rejects_incorrect_card_power():
    response = client.post(
        "/api/v1/game/strategy",
        json={
            "trump": "♠",
            "legal_cards": [
                {"code": "A♠", "suit": "♠", "power": 0},
            ],
        },
    )
    assert response.status_code == 422

def test_game_strategy_uses_lowest_card_when_only_trumps_are_legal():
    response = client.post(
        "/api/v1/game/strategy",
        json={
            "trump": "♠",
            "legal_cards": [
                {"code": "A♠", "suit": "♠", "power": 12},
                {"code": "4♠", "suit": "♠", "power": 2},
                {"code": "J♠", "suit": "♠", "power": 9},
            ],
        },
    )
    assert response.status_code == 200
    assert response.json()["selected_card"] == "4♠"


def test_game_strategy_rejects_invalid_trump_suit():
    response = client.post(
        "/api/v1/game/strategy",
        json={
            "trump": "X",
            "legal_cards": [
                {"code": "A♠", "suit": "♠", "power": 12},
            ],
        },
    )
    assert response.status_code == 422


def test_game_strategy_rejects_rank_power_mismatch_for_low_card():
    response = client.post(
        "/api/v1/game/strategy",
        json={
            "trump": "♥",
            "legal_cards": [
                {"code": "2♣", "suit": "♣", "power": 12},
            ],
        },
    )
    assert response.status_code == 422


def test_ai_assist_rejects_unknown_task():
    response = client.post(
        "/api/v1/ai/assist",
        json={"task": "payments", "prompt": "Do something"},
    )
    assert response.status_code == 422


def test_ai_assist_rejects_empty_prompt():
    response = client.post(
        "/api/v1/ai/assist",
        json={"task": "music", "prompt": ""},
    )
    assert response.status_code == 422


def test_music_assist_uses_safe_fallback_without_claiming_model_use():
    response = client.post(
        "/api/v1/ai/assist",
        json={"task": "music", "prompt": "Suggest background music"},
    )
    assert response.status_code == 200
    body = response.json()
    assert body["provider"] == "safe-fallback"
    assert body["fallback"] is True
    assert "مجوز" in body["reply"]
