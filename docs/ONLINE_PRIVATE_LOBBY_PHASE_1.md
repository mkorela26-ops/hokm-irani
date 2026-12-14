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

## Not included yet
Account UI/session persistence in Android, matchmaking queue, invitation links, chat, authoritative card play, reconnect snapshots and reward settlement are subsequent phases. This migration and Edge Function must be deployed to the intended Supabase environment before clients can use them.
