# Hokm Irani

Android starter project. Build APK with GitHub Actions.

## AI-first product requirement

The product should use the strongest practical free/open-weight AI components available at implementation time across the full game, not only opponent card play. Prefer self-hosted or on-device inference and permissively licensed models; avoid mandatory paid APIs and recurring per-user AI fees. Re-check model quality, maintenance, hardware requirements, and commercial-use licenses before selecting or upgrading any model.

### AI responsibilities

- **Gameplay:** strategy agents for the three computer opponents, difficulty levels, partner coordination, move explanations, and adaptive play. The rules engine remains deterministic and authoritative; AI proposes legal moves and never overrides card-following, turn order, scoring, or server validation.
- **Avatars and cosmetics:** optional prompt-based avatar concepts, culturally respectful clothing and accessory variations, consistent character identity, and moderation of user-generated content. Pre-generate and cache approved assets where possible so gameplay does not require expensive image inference.
- **Music and sound:** original, rights-cleared background music and sound variations, mood-aware playlists, and per-player volume/preferences. Use only models and assets whose licenses permit the intended commercial use; do not imitate copyrighted tracks or artists.
- **Advertising and business operations:** discover potential advertisers, classify suitable businesses, draft outreach and campaign proposals, organize approved creative assets, and report campaign performance. Human approval is required before sending outreach, accepting terms, publishing ads, or spending money.
- **Player experience and safety:** help, tutorials, localization, support triage, moderation, fraud signals, and responsible anti-cheat review, with privacy safeguards and human escalation for consequential actions.

### Cost, privacy, and reliability principles

- “Free model” does not mean free hosting: GPU servers, bandwidth, storage, and moderation can still cost money. Budget for infrastructure and scale gradually.
- Prefer open models that can be self-hosted, with a lightweight fallback when the AI service is unavailable. Keep core card gameplay playable without a network connection.
- Do not put secret keys in the Android app. Route optional cloud inference through a secured backend, apply rate limits, and never send unnecessary personal data to models.
- Maintain a model registry recording model name/version, license, commercial-use conditions, hardware needs, evaluation results, and fallback.
- Evaluate opponent strength, latency, avatar consistency, music quality, ad relevance, safety, and cost before deployment. Update models only after regression tests.
- Keep generated advertising, avatar uploads, and public player content behind moderation and approval controls.
