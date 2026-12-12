from fastapi import FastAPI
from pydantic import BaseModel, Field

from .providers import SafeFallbackProvider

app = FastAPI(
    title="Hokm Irani AI Backend",
    version="0.1.0",
    description="Secure backend boundary for game, avatar, music and advertising AI.",
)
provider = SafeFallbackProvider()


class AssistantRequest(BaseModel):
    task: str = Field(pattern="^(gameplay|avatar|music|advertising|general)$")
    prompt: str = Field(min_length=1, max_length=2000)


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
