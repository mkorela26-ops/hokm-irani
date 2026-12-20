# Incremental import audit: HokmUnity-Full ZIP

Date: 2026-12-20

## Source examined

- Library archive: `HokmUnity-Full (2)(1)(1).zip` (54,613 bytes, 47 ZIP entries).
- Target base: `feature/unity-cloud-validation` at `11f90d45da9bef8ac7c1423beb8ba92dd04a6778`.
- Unity project target: `UNITY_CLIENT/`, Unity `6000.0.58f1`.

The three companion notes named in the handoff (`PHASE3_OFFLINE_ANDROID_PREP.txt`, `TEXTMESHPRO_SETUP.txt`, and `HOKM_UI_CONTROLLER_ANALYSIS.txt`) were not present in the accessible conversation or Library files during this audit. They must be re-attached before their contents can be applied.

## Imported in this branch

- `Assets/Scripts/AI/SimpleHokmAI.cs`
- `Assets/Scripts/AI/SimpleHokmAI.cs.meta`

This module is isolated from Unity UI and uses only the existing `HokmIrani.Core` API (`HokmCard`, `TrickPlay`, and `HokmRules.Beats`). It is an incremental candidate, not a claim of Unity Editor validation.

## Deliberately not imported

- ZIP `Core/`: duplicates existing `HokmIrani.Core` types. Replacing these would overwrite the current deterministic rules/hand/match implementation and its tests.
- ZIP `UI/`: references TextMeshPro and Unity UI. The current `Packages/manifest.json` declares URP and Test Framework only; TMP/UGUI package resolution and scene wiring have not been verified.
- ZIP `Cards/` and `Animation/`: cross-reference one another and Unity UI components; defer until the UI package set and card prefab/material pipeline are confirmed.
- ZIP `Network/`: requires endpoint/schema/auth compatibility review against the current backend. Do not treat its client as production online networking.
- ZIP `backend/app/__pycache__/*.pyc`: generated Python bytecode; never import into source control.

## Validation status

- Static source/API review: performed for the standalone AI module.
- Unity Editor compile / package resolve: not run (Unity Editor unavailable here).
- EditMode / PlayMode tests: not run.
- Android build / APK: not run.
- Backend tests: not run as part of this import.

## Next safe integration steps

1. Re-attach the three companion TXT notes.
2. Open `UNITY_CLIENT/` in Unity `6000.0.58f1`, resolve packages, and compile.
3. Add focused tests for `SimpleHokmAI.ChooseCard` (partner-winning discard, lowest winning card, void-suit trumping, and lead selection).
4. Review the UI/card scripts and explicitly add the required TMP/UGUI package dependencies only after Editor validation.
5. Review network DTOs and endpoints against the current backend before importing the network client.

This branch is based on the existing Unity 6 feature branch. It does not modify `main` and does not replace Git history.
