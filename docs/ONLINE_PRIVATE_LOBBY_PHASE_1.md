# Online private-room lobby — phase 1

This phase adds authenticated private-room creation, room-code joining, lobby lookup and member-only Realtime Presence.

## API
Supabase Edge Function: `private-lobby` (JWT verification enabled).

POST body:
- `{ "action": "create", "display_name": "…", "match_length": 3 | 7 }`
- `{ "action": "join", "display_name": "…", "room_code": "A1B2C3D4" }`
- `{ "action": "lookup", "room_code": "A1B2C3D4" }`

Every request requires a valid Supabase Auth bearer token. The user id is taken from Auth, never from request JSON. Room codes are eight uppercase hexadecimal characters. Four human seats are assigned under a row lock; the match changes from waiting to active when the fourth player joins. Repeated joins by the same account return the existing seat.

## Realtime
Private channel topic: `match:<match-uuid>`. Realtime RLS permits Presence read/write only to authenticated members of that match. Client Broadcast and client-supplied game-state writes are not authorized. Presence is advisory (online/offline only) and is never game authority.

## Security boundary
- Service-role key stays in Edge Function secrets; it is never returned to the Android app.
- Private schema tables remain inaccessible to anon/authenticated clients.
- The RPCs accepting user IDs are executable only by service_role; the Edge Function derives that ID from a verified Auth token.
- Room lookup returns only public lobby information (seat, display name, team, player kind).
- No card hands, deck seed, scores, winner, coin balance or game commands are exposed by this phase.

## Deployment status
- Migration `online_private_lobby_phase_1` applied to the connected Supabase project on 2026-12-15.
- Edge Function `private-lobby` deployed and ACTIVE with JWT verification enabled.
- SQL privilege checks confirmed the three room RPCs are executable only by `service_role`; the Realtime membership helper is executable by authenticated users and returns only a boolean.
- Realtime Presence policies were installed. The project-level Realtime setting that disables public channels still needs a dashboard/configuration check before client subscriptions are enabled.

## Android client status
The Android branch now includes:
- Email/password sign-up and sign-in against Supabase Auth.
- Local session persistence with refresh-token renewal and sign-out.
- Private-room creation for three- or seven-hand matches.
- Joining by eight-character invite code, copying the code, and refreshing the four-seat lobby list.
- Public Supabase publishable key is configured in BuildConfig; no service-role key is present in the APK.

The lobby UI currently refreshes manually. Realtime Presence subscriptions, automatic lobby updates, random matchmaking, invitations, chat, authoritative card play, reconnect snapshots and reward settlement remain subsequent phases. Filling the fourth seat marks the room active, but does not yet start a server-authoritative card game.
