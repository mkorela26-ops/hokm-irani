# Hokm Irani — Unity Client

The primary game client is moving to **Unity + C#**. The existing Kotlin Android app is retained during migration as a reference and compatibility baseline; it is not deleted or silently replaced.

## Target architecture

- **Unity client (C#):** 3D rooms, Iranian interior environments, tables, card rendering, animation, audio, UI, accessibility and device-quality scaling.
- **Authoritative backend:** identity, matchmaking, private rooms, turn validation, scoring, match completion, rewards, anti-cheat and persistence. Clients never decide currency or final results.
- **Rules layer:** deterministic Hokm rules shared by server and client tests. The client may predict presentation but server state is authoritative online.
- **AI services:** AI proposes a move only from the legal-card set supplied by the rules engine. AI outages must never block a valid game.
- **Content pipeline:** versioned card faces/backs, 3D room assets, materials, lighting, audio and localization. Use original/licensed assets only.

## Account onboarding

- The first launch must show the registration/sign-in screen immediately after the splash screen and before the home screen or any room.
- Players choose exactly one preferred identifier: phone number or email. Both routes use one-time verification codes; neither should require the other identifier.
- Preserve the authenticated session securely and require server-verified identity for online play. Do not treat display names or client-provided user IDs as authentication.
- Match the Android reference flow and test both email and SMS verification, expired/incorrect codes, resend limits, and session restoration.

## Unity project creation

Create a Unity 6 LTS project (3D URP template) in this directory using Unity Hub, then copy Assets/ into the generated project. Commit the Unity-generated Packages/manifest.json, ProjectSettings/, and .meta files from the Unity Editor. Do not hand-author Unity-generated GUID metadata.

Recommended baseline:
- Universal Render Pipeline (URP), with scalable quality tiers.
- Input System package.
- Addressables for room/card/audio content where it materially reduces initial download size.
- TextMeshPro for Persian UI; verify right-to-left shaping and numeral formatting on device.
- Unity Test Framework for edit-mode rules tests and play-mode presentation tests.
- A maintained networking solution selected after a latency/load prototype; keep transport behind an interface.

## Migration sequence

1. Preserve and test Kotlin rules and backend contracts.
2. Establish C# deterministic rules, seeded dealing, hand-state transitions and 3/7-hand match lifecycle tests.
3. Add Unity scene/bootstrap, responsive UI and card/table presentation.
4. Add room selection and production-quality 3D environments.
5. Connect authenticated online sessions and server-authoritative game state.
6. Port AI, music, rewards, ads and tournament flows behind backend APIs.
7. Run device, network, security, accessibility and performance tests.
8. Switch Android release delivery only after feature parity and acceptance tests.

## Quality gates

- No overlapping or duplicated cards; stable card identity and deterministic layout.
- No client-side reward grants or trusted client scoring.
- 4 players, 52-card deck, 13 cards/player, 13 tricks/hand.
- Follow-suit validation, turn order, trick resolution, 13-trick hand completion and 3/7-hand match lifecycle covered by automated tests.
- Match length means 3 or 7 complete hands, not tricks.
- Quality tiers must scale GPU/CPU/memory use across supported Android devices.
- Offline fallback for practice; network loss/reconnect must not corrupt a hand.
