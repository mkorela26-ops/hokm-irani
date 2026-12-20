# Offline Match Session

## Scope

`HokmOfflineGameSession` is the orchestration layer between the pure Hokm rules engine and a future Unity presentation layer. It supports one human seat and three local AI seats for 3-hand or 7-hand matches.

It does not implement online play, account/authentication, rewards, persistence, animations, or UI. Online games must continue to be validated by the backend.

## State flow

- `AwaitingTrumpSelection`: the human is the current hakem and must call `ChooseTrump`.
- `Playing`: one card may be played by the current seat. Use `PlayHumanCard` for the human and `AdvanceAiTurn` for an AI seat.
- `HandComplete`: the presentation layer can show the completed hand result, then call `ContinueAfterHand`.
- `MatchComplete`: the configured 3 or 7 complete hands have finished.

AI turns are deliberately advanced one at a time. The presentation layer controls pacing and animation rather than having the rules/session layer run Unity coroutines or timers.

## Integration contract

A future table UI should:

1. Construct one session with match length, human seat, initial hakem and a seed.
2. Show the human's 13 cards from `GetHumanHand()`.
3. If awaiting trump, show the four suit choices and call `ChooseTrump`.
4. Enable card input only when `IsHumanTurn` is true. Call `PlayHumanCard(card.Id)`.
5. When it is an AI turn, schedule one `AdvanceAiTurn()` call and animate the returned `PlayResult`.
6. When the status becomes `HandComplete`, display the result before calling `ContinueAfterHand()`.
7. When `MatchComplete`, display the winning team and return to the offline lobby.

The session exposes the current hand/trick and match scores for rendering. UI code must not mutate core state directly.

## AI trump choice

For an AI hakem, the suit with the largest card count is selected; ties are broken by the sum of ranks in that suit. This is a deterministic starter heuristic, not a claim of expert-level strategy.

## Validation

The .NET CI project compiles the session alongside the rules and AI and includes tests for human trump selection, AI hakem startup, and completion of a full 3-hand match. Unity Editor, device rendering and Android APK validation remain separate checks requiring a configured Unity license and Editor runner.
