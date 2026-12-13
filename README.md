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

## Deploy the backend (free test environment)

A Render Blueprint is provided in `render.yaml`. To create the service:

1. Sign in to Render and choose **New → Blueprint**.
2. Connect the GitHub repository `mkorela26-ops/hokm-irani`.
3. Select the repository and deploy the `hokm-irani-api` service.
4. After deployment, copy the HTTPS service URL (for example, `https://your-service.onrender.com`).
5. Build Android with Gradle property `API_BASE_URL` set to that URL. Do not add secrets to the Android app.

The free Render service sleeps after 15 minutes without traffic and may take about one minute to wake. It is suitable for testing, not production uptime. The current backend uses a safe fallback; a real AI model is not connected yet.

Backend health endpoint: `/health`
AI capability status: `/api/v1/ai/status`


## Latest gameplay update
- The complete 13-card hand remains visible throughout a trick.
- Cards that cannot legally follow the led suit are dimmed and cannot be selected.


## Guarded autonomous maintenance agent

A scheduled GitHub Actions agent can review a bounded set of Kotlin/game source files every six hours, propose at most one small improvement, run unit tests, and open a pull request. It never merges or publishes changes automatically.

To use the free OpenRouter model router:

1. Create a free account at https://openrouter.ai/ and create an API key at https://openrouter.ai/keys.
2. In GitHub **Settings → Secrets and variables → Actions → New repository secret**, add `OPENROUTER_API_KEY` with that key.
3. In **Settings → Secrets and variables → Actions → Variables → New repository variable**, add `OPENROUTER_MODEL` with the value `openrouter/free`.
4. Open **Actions → Autonomous Maintenance Agent → Run workflow** for the first manual run.

The `openrouter/free` router selects an available free model automatically. Free model usage is rate-limited (currently 20 requests/minute and 50 requests/day for free variants); availability and model quality can vary. Do not add credits or enable paid usage for this setup. The agent uses OpenRouter's OpenAI-compatible Chat Completions API.

The agent is intentionally restricted to selected source/test/documentation paths. Review every proposed diff and test result before merging. ChatGPT subscriptions and OpenRouter API usage are separate.
