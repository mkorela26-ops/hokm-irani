from fastapi import FastAPI
from pydantic import BaseModel, Field, model_validator

from .providers import ConfiguredAIProvider

app = FastAPI(
    title="Hokm Irani AI Backend",
    version="0.2.0",
    description="Secure backend boundary for game, avatar, music and advertising AI.",
)
provider = ConfiguredAIProvider()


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
        "status": "connected" if provider.connected else ("configured" if provider.configured else "needs_configuration"),
        "provider": provider.model if provider.configured else "safe-fallback",
        "configured": provider.configured,
        "model_connected": provider.connected,
        "required_environment": ["AI_BASE_URL", "AI_API_KEY", "AI_MODEL"],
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
    fallback_card = min(pool, key=lambda card: card.power)
    candidates = [card.code for card in request.legal_cards]
    prompt = (
        "در بازی حکم فقط یکی از کارت‌های مجاز زیر را انتخاب کن. "
        "فقط کد کارت را بدون توضیح برگردان. "
        f"خال حکم: {request.trump}. کارت‌های مجاز: {', '.join(candidates)}"
    )
    reply = await provider.generate("gameplay", prompt)
    proposed = reply.text.strip().strip("\"' ")
    selected_code = proposed if proposed in candidates else fallback_card.code
    model_used = (not reply.fallback) and selected_code == proposed
    return {
        "selected_card": selected_code,
        "policy": "model-legal-card" if model_used else "legal-lowest-card-fallback",
        "model_used": model_used,
        "provider": reply.provider,
    }
