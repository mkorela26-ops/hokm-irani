# Online authority contract

## Security boundary
The Unity client is untrusted. Its local Hokm rules are for responsiveness and presentation only. The backend is the sole authority for player identity, seats, private hands, legal moves, turn order, trick winners, hand/match results, balances and rewards.

## Play command
A client submits a `HokmPlayCommand` containing:
- `matchId`: active match identifier.
- `commandId`: unique opaque idempotency key generated once per user action.
- `playerId`: claimed player identifier; never trusted without binding it to the authenticated session.
- `playerSeat`: claimed seat 0..3; server checks the authenticated account owns that seat.
- `expectedRevision`: last authoritative match revision observed by the client.
- `cardId`: card the player requests to play.

The server must reject malformed values, authenticate the session, verify match membership and active status, compare the revision, verify turn and card ownership, enforce follow-suit, and calculate the resulting state itself.

## Atomic processing requirements
1. Deduplicate by (matchId, authenticatedPlayerId, commandId). Replaying the same command returns the original receipt and must not apply the move twice.
2. Check expectedRevision and apply the move in one atomic transaction. A stale revision returns the latest public revision/state needed for resynchronization.
3. Increment the authoritative revision exactly once for an accepted command.
4. Persist the command receipt with the state transition in the same transaction.
5. Never accept client-supplied winners, trick counts, match results, balances, reward amounts, or card ownership as facts.

## Private information
A player's hand is sent only to that authenticated player. Opponents receive public played cards, current trick, public score, turn and revision only. Do not send the full deck, seed, shuffle state or other players' hands to clients.

## Transport and operational controls
Use TLS, short-lived authenticated sessions, server-side rate limits, audit logs, replay protection, and authorization checks on every command. Keep service credentials and signing secrets off the Unity client. Rewards are granted only after the backend completes and verifies the configured 3- or 7-hand match.

## Reconnection
On reconnect, the client requests a server snapshot. The server returns the current public state and only that player's private hand, tagged with the authoritative revision. The client discards speculative state and reconciles to the snapshot.

## Current implementation boundary
The repository contains a typed client command envelope and shared rejection/receipt types. These types do not implement networking, authentication, transactions, or server security. Those remain backend work and must be tested server-side before online release.
