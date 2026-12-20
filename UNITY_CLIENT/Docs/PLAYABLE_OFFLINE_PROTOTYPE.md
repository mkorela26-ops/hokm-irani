# Hokm Irani — Offline Playable Prototype

## Scope

This branch builds on the existing offline session and AI implementation from PR #23 and adds a runtime UGUI interface plus an Editor scene creator.

The prototype is intended for local validation of a complete match with one human (seat 0) and three AI players. It is not the final art pass and it is not an online client.

## Open in Unity

- Unity Editor: **6000.0.58f1** (see `ProjectSettings/ProjectVersion.txt`).
- Open the `UNITY_CLIENT` folder.
- Allow Package Manager to resolve packages, including `com.unity.ugui`.
- In the Editor menu choose **Hokm Irani → Create Playable Offline Scene**.
- Press Play.
- Choose a 3-hand or 7-hand match.
- Seat 0 is the human and starts as hakem. Choose a trump suit.
- Tap only enabled cards. The three AI seats play automatically.
- Continue after each completed hand; the match result is displayed at the end.

## Implemented in this branch

- Runtime UGUI main menu with 3-hand and 7-hand options.
- Trump selection for the human hakem.
- Human card buttons are enabled only for legal moves; the core engine validates every play again.
- One AI turn is advanced at a time with a configurable delay.
- Current trick, hand count, team hand wins and match result are displayed.
- A PlayMode smoke test checks that the controller creates a Canvas and main-menu buttons.
- The existing 3D room/table bootstrap remains as a temporary scene blockout.

## Known limitations — do not treat as release-ready

- The 3D room is still a primitive blockout, not a finished FBX Iranian interior.
- Cards use text rank/suit marks; final face-card artwork and card textures are not included.
- The current UGUI text uses Unity's built-in legacy Text component. Full Persian glyph shaping and RTL layout have not yet been validated; a proper RTL/TMP integration remains required.
- The scene is created from the Editor menu. The scene must be added to Build Settings before a normal Android build if the project does not use a custom build scene list.
- Unity Editor compile, PlayMode execution and Android APK creation must be confirmed by Unity GameCI or a local Unity Editor run. A source commit is not evidence that these tests passed.
- Online play, accounts, OTP, payments, ads, league, Shlem and production 3D assets are out of scope.

## Validation

The previously reported .NET result (35/35) covers core/session tests only. This branch adds a Unity PlayMode UI smoke test, but it is considered **not run** until a GameCI result is attached to the PR.

The Unity Cloud Validation workflow requires the repository Actions secret `UNITY_LICENSE`. Add it only in GitHub Settings → Secrets and variables → Actions; never paste the license or credentials into chat or source control.
