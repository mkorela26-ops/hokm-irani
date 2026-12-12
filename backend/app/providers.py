"""Provider boundary for future local or hosted AI models."""
from dataclasses import dataclass
from typing import Protocol


@dataclass
class AIReply:
    text: str
    provider: str
    fallback: bool = False


class AIProvider(Protocol):
    async def generate(self, task: str, prompt: str) -> AIReply: ...


class SafeFallbackProvider:
    """No-key baseline; deliberately avoids pretending a model is connected."""

    async def generate(self, task: str, prompt: str) -> AIReply:
        messages = {
            "gameplay": "موتور قوانین بازی باید حرکت مجاز را تعیین کند؛ پیشنهاد هوش مصنوعی فقط راهنماست.",
            "avatar": "برای آواتار، ابتدا طرح فرهنگی و پوشش انتخاب‌شده باید بررسی و تأیید شود.",
            "music": "فقط موسیقی دارای مجوز یا ساخته‌شده برای بازی قابل استفاده است.",
            "advertising": "پیشنهاد تبلیغ آماده بررسی است؛ ارسال پیام یا انتشار تبلیغ بدون تأیید مدیر انجام نمی‌شود.",
            "general": "زیرساخت هوش مصنوعی آماده اتصال به ارائه‌دهنده مدل است."
        }
        return AIReply(
            text=messages.get(task, messages["general"]),
            provider="safe-fallback",
            fallback=True,
        )
