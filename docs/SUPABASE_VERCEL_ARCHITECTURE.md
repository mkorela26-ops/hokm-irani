# Supabase + Vercel integration plan

## Current connection status (checked 2026-12-14)
- Supabase connector authenticated, but `list_projects` returned an empty project list. No project ID is available to inspect or migrate.
- Vercel team `mkorela26-2666` is visible on the Hobby plan; Git deployment context reports no linked projects. Searching that team for `hokm` returned no project.
- No database schema, deployment, environment variable, paid resource, or production setting was changed as part of this assessment.

## Target architecture for Hokm Irani

### Supabase — game backend and player data
- **Auth:** account registration, login, refreshable sessions and identity binding. Server-side authorization must use authenticated identity, never client-supplied player IDs or editable user metadata.
- **Postgres:** profiles, match records, seats, match revisions, public match state, private hands, command idempotency receipts, results, coin ledger, reward claims and audit events.
- **Realtime:** broadcast accepted server events (turn changed, card played, trick completed, score changed, match completed). Clients subscribe for low-latency updates but never publish trusted game state.
- **Edge Functions / database transactions:** accept player commands, authenticate, lock/check match revision, validate turn/card ownership/follow-suit, apply one atomic transition, persist an idempotency receipt, and broadcast only after commit.
- **Storage:** user avatars and approved user-uploaded media with private buckets and signed access where appropriate. Large Unity Addressables should be versioned and CDN-served, not loaded from a database row.

### Vercel — web surfaces and supporting services
- Host the public website, support pages, admin dashboard and campaign-management UI.
- Use Functions for web APIs and integrations that do not need to be on the latency-critical card-play path.
- Use Cron/Queues/Workflow only for durable tasks such as campaign follow-ups, moderation queues, scheduled reports and notification fan-out, after checking plan limits and product availability.
- Serve versioned web/static assets through the CDN. Keep game content bundles immutable and cacheable.
- Keep preview deployments separate from production and require explicit promotion for production releases.

## Online card-play protocol
The Unity client sends the versioned command envelope defined in `UNITY_CLIENT/Assets/Scripts/Core/HokmPlayCommand.cs`.
The backend must:
1. Bind the authenticated Supabase user to the seated player; ignore any untrusted player identity claim.
2. Deduplicate `(match_id, authenticated_user_id, command_id)`.
3. Check expected revision and process the command atomically.
4. Enforce active match, current turn, card ownership, follow-suit and hand completion using server-side rules.
5. Increment revision exactly once and persist the command receipt in the same transaction.
6. Send each player only their own private hand; other players receive public state only.
7. Compute all winners, match results and coin rewards on the server. Never trust a client result or balance.
8. On reconnect, return a revision-tagged authoritative snapshot and reconcile the client to it.

## Performance and quality targets
- Keep the card-play path short: one authenticated command, one atomic state transition, then asynchronous event fan-out.
- Store compact public state and private hands separately; avoid broadcasting the full deck or every player's hand.
- Use indexes for active match lookup, player membership, revision, idempotency keys and reward-ledger queries.
- Use connection pooling / supported Supabase clients and keep server regions close to the majority of players after measuring real latency.
- Add load tests for concurrent rooms, reconnect storms, duplicate commands and race conditions before public launch.
- Instrument command acceptance/rejection, transaction latency, realtime delivery delay, reconnect recovery and database saturation.
- Preserve deterministic C# rules as client-side prediction only; backend implementation is the final authority and needs parity tests against the C# test vectors.

## Security and operations
- Never put Supabase service-role/secret keys, Vercel tokens or signing secrets in Unity or any public client bundle.
- Use publishable Supabase keys only in clients, with RLS enabled on every exposed table and ownership-specific policies.
- Validate authorization inside every privileged function. Avoid SECURITY DEFINER unless a reviewed requirement demands it.
- Use separate development, preview and production environments; do not test destructive migrations against production.
- Maintain append-only coin ledger entries and idempotent reward claims. Grant match rewards only after server-verified completion of the full 3- or 7-hand match.
- Require human approval before launching ad campaigns, sending commercial outreach or spending money.

## Implementation gate
Do not deploy or mutate a Supabase database until the intended project appears in the connected account and its ID, region, health, schema and current migrations are inspected. Do not create a Vercel project or billed sandbox without an explicit decision about the project and any resulting costs. Once the Supabase project is visible, inspect tables, migrations, Edge Functions, RLS and security/performance issues before designing the first migration.
