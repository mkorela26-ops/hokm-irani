"""Server-side OpenAI-compatible provider with a truthful safe fallback."""
import os
from dataclasses import dataclass
from typing import Protocol

import httpx


@dataclass
class AIReply:
    text: str
    provider: str
    fallback: bool = False


class AIProvider(Protocol):
    async def generate(self, task: str, prompt: str) -> AIReply: ...


class ConfiguredAIProvider:
    """Calls an OpenAI-compatible chat-completions endpoint using server secrets only."""

    def __init__(self) -> None:
        self.base_url = os.getenv("AI_BASE_URL", "https://generativelanguage.googleapis.com/v1beta/openai").strip().rstrip("/")
        self.api_key = os.getenv("AI_API_KEY", "").strip()
        self.model = os.getenv("AI_MODEL", "gemini-3.1-flash-lite").strip()
        self.connected = False

    @property
    def configured(self) -> bool:
        return bool(self.base_url and self.api_key and self.model)

    async def generate(self, task: str, prompt: str) -> AIReply:
        if not self.configured:
            return fallback_reply(task)
        try:
            async with httpx.AsyncClient(timeout=25.0) as client:
                response = await client.post(
                    f"{self.base_url}/chat/completions",
                    headers={"Authorization": f"Bearer {self.api_key}"},
                    json={
                        "model": self.model,
                        "messages": [
                            {"role": "system", "content": "You are the assistant for Hokm Irani. Reply in Persian unless structured output is requested. Never change game rules."},
                            {"role": "user", "content": prompt},
                        ],
                        "temperature": 0.2,
                    },
                )
                response.raise_for_status()
                data = response.json()
                answer = data["choices"][0]["message"]["content"]
                if not isinstance(answer, str) or not answer.strip():
                    raise ValueError("Empty model response")
                self.connected = True
                return AIReply(text=answer.strip(), provider=self.model, fallback=False)
        except Exception:
            self.connected = False
            return fallback_reply(task)


def fallback_reply(task: str) -> AIReply:
    messages = {
        "gameplay": "موتور قوانین بازی باید حرکت مجاز را تعیین کند؛ پیشنهاد هوش مصنوعی فقط راهنماست.",
        "avatar": "برای آواتار، ابتدا طرح فرهنگی و پوشش انتخاب‌شده باید بررسی و تأیید شود.",
        "music": "فقط موسیقی دارای مجوز یا ساخته‌شده برای بازی قابل استفاده است.",
        "advertising": "پیشنهاد تبلیغ آماده بررسی است؛ ارسال پیام یا انتشار تبلیغ بدون تأیید مدیر انجام نمی‌شود.",
        "general": "زیرساخت هوش مصنوعی آماده اتصال به ارائه‌دهنده مدل است.",
    }
    return AIReply(text=messages.get(task, messages["general"]), provider="safe-fallback", fallback=True)
