# Hokm Irani — Unity 6 / URP client foundation

This folder is the beginning of a **parallel Unity client**, not a completed engine migration.

## Pinned toolchain

- Unity Editor: 6000.0.58f1
- Render pipeline: Universal Render Pipeline 17.0.3
- Target: Android, minimum API level to be aligned with the existing Android app (23) during export.

## Migration boundary

The existing Android application remains the shipping host while the Unity client is prepared. Do not remove or replace the Kotlin application, game rules, backend, player data, or current APK workflow until the Unity build and Android integration are verified.

The intended integration is Unity as a Library inside the existing Android application. Kotlin remains responsible for Android lifecycle, account/session handoff and platform permissions; the deterministic Hokm rules/server remain authoritative. Unity owns 3D room rendering, table presentation, cards, animation, lighting and audio presentation.

## Rendering requirements

- URP mobile renderer; avoid desktop-only features and expensive full-screen effects.
- Separate scene/prefab for each of the ten Iranian rooms. A room selection must load its matching environment into the actual match, deal and trump-selection views.
- PBR materials, baked lighting where practical, controlled real-time shadows, LODs, texture compression and adaptive quality tiers.
- Vulkan may be enabled as a tested graphics API, but must not be forced without device coverage and a verified OpenGL ES fallback.
- Keep card layout deterministic: one authoritative card transform per card, stable sorting/layering, and no animation-driven re-parenting during a deal.

## Current status

A first procedural 3D room prototype scene now exists at `Assets/Scenes/HokmRoomPrototype.unity`. It generates a low table, four seats, room walls/trim, warm lighting, a camera and a 52-card four-seat demo deal at runtime (the local player's cards face-up, opponents' cards face-down). The ten room presets now add different architectural silhouettes and details (Qajar columns, courtyard window panels/fountain, teahouse beams, adobe dome/niches, mirror-hall panels, garden veranda, merchant alcoves, caravanserai pillars, timber framing and a grand salon ceiling). These are still procedural greybox geometry and material blocks, not finished photorealistic art or ten fully authored scenes.

The prototype scene uses Unity scene-root serialization and references the runtime builder component. The project still does **not** contain production PBR models/textures, ten authored room scenes, real card-face assets/animations, Unity Android export, or a verified Unity build. The current Android app continues to build independently.

## Next migration gates

1. Open this folder with the pinned Unity editor and generate/validate the project metadata.
2. Add a minimal playable test scene and URP pipeline assets; validate on Android hardware.
3. Build Unity as an Android library and integrate it behind a feature flag in the Kotlin host.
4. Port room/table/card presentation, then connect it to the existing game state contract.
5. Only after device tests pass, switch the default gameplay renderer and retire the OpenGL renderer.


## Art direction and asset production

The visual direction is now produced without a paid third-party image API. Ten distinct Iranian room concepts have been generated as visual references in the development session and split into individual room images for review. They are concept references only: they are not yet imported into this Git branch, and they do not replace modeled 3D geometry, PBR materials, lighting, collision setup or device optimization.

For production, each approved room reference should be rebuilt as a Unity environment with modular meshes, physically based materials, baked lighting where practical, LODs and mobile texture compression. Card faces should remain deterministic UI/vector assets so ranks and suit symbols are always correct; the card back can use a dedicated ornamental texture.

No xAI/Grok API key, billing secret or automated Grok generation workflow is required or used.

### Android room-selection bridge

The prototype GameObject is named `HokmRoomController`. The Android host can select one of the ten room presets after Unity has loaded by calling `UnityPlayer.UnitySendMessage("HokmRoomController", "SelectRoomFromAndroid", "4")`, where the final string is an index from `0` to `9`. The selected index is persisted in Unity PlayerPrefs under `hokm.roomStyle`. This is a bridge contract for the later Unity-as-a-Library integration; it does not mean the existing Kotlin app is already embedding Unity.


### Deterministic card-game core

The Unity runtime now includes a pure C# 52-card deck model, seeded Fisher–Yates shuffle, four-player 13-card deal, and four-card trick winner evaluation with trump/lead-suit precedence. EditMode tests cover deck uniqueness, repeatable shuffles, complete dealing and trick outcomes. These routines are presentation-side foundations only: the production server remains authoritative for online match state and anti-cheat validation. Unity Editor test execution is still pending because the Unity Editor/license is not available in this repository automation environment.
