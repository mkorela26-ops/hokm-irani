from fastapi import FastAPI
from pydantic import BaseModel, Field, model_validator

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
    code: str = Field(pattern=r"^(10|[2-9JQKA])[♠♥♦♣]$")
    suit: str = Field(pattern="^[♠♥♦♣]$")
    power: int = Field(ge=0, le=12)

    @model_validator(mode="after")
    def validate_card_identity(self):
        rank = self.code[:-1]
        suit = self.code[-1]
        expected_power = ["2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A"].index(rank)
        if suit != self.suit or self.power != expected_power:
            raise ValueError("card code, suit and power must describe the same card")
        return self


class StrategyRequest(BaseModel):
    legal_cards: list[LegalCard] = Field(min_length=1, max_length=13)
    trump: str = Field(pattern="^[♠♥♦♣]$")

    @model_validator(mode="after")
    def reject_duplicate_cards(self):
        codes = [card.code for card in self.legal_cards]
        if len(codes) != len(set(codes)):
            raise ValueError("legal_cards must not contain duplicate cards")
        return self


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
