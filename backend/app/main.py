from fastapi import FastAPI
from pydantic import BaseModel, Field

from .providers import SafeFallbackProvider

app = FastAPI(
    title="Hokm Irani AI Backend",
    version="0.2.0",
    description="Secure backend boundary for game, avatar, music and advertising AI.",
)
provider = SafeFallbackProvider()


class AssistantRequest(BaseModel):
    task: str = Field(pattern="^(gameplay|avatar|music|advertising|general)$")
    prompt: str = Field(min_length=1, max_length=2000)


class LegalCard(BaseModel):
    code: str = Field(min_length=2, max_length=4)
    suit: str = Field(pattern="^[♠♥♦♣]$")
    power: int = Field(ge=0, le=12)


class StrategyRequest(BaseModel):
    legal_cards: list[LegalCard] = Field(min_length=1, max_length=13)
    trump: str = Field(pattern="^[♠♥♦♣]$")


@app.get("/health")
async def health():
    return {"status": "ok", "service": "hokm-irani-backend"}


@app.get("/api/v1/ai/status")
async def ai_status():
    return {
        "status": "scaffold",
        "provider": "safe-fallback",
        "model_connected": False,
        "supported_tasks": ["gameplay", "avatar", "music", "advertising", "general"],
    }


@app.post("/api/v1/ai/assist")
async def assist(request: AssistantRequest):
    reply = await provider.generate(request.task, request.prompt)
    return {
        "task": request.task,
        "reply": reply.text,
        "provider": reply.provider,
        "fallback": reply.fallback,
        "requires_human_approval": request.task == "advertising",
    }


@app.post("/api/v1/game/strategy")
async def game_strategy(request: StrategyRequest):
    # The server accepts only cards already declared legal by the rules engine.
    # This baseline policy never invents or authorizes a move.
    non_trumps = [card for card in request.legal_cards if card.suit != request.trump]
    pool = non_trumps or request.legal_cards
    selected = min(pool, key=lambda card: card.power)
    return {
        "selected_card": selected.code,
        "policy": "legal-lowest-card-fallback",
        "model_used": False,
    }
