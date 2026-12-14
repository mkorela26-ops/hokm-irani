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

A first procedural 3D room prototype scene now exists at `Assets/Scenes/HokmRoomPrototype.unity`. It generates a low table, four seats, room walls/trim, warm lighting, a camera and demo cards at runtime. The ten room presets now add different architectural silhouettes and details (Qajar columns, courtyard window panels/fountain, teahouse beams, adobe dome/niches, mirror-hall panels, garden veranda, merchant alcoves, caravanserai pillars, timber framing and a grand salon ceiling). These are still procedural greybox geometry and material blocks, not finished photorealistic art or ten fully authored scenes.

The prototype scene uses Unity scene-root serialization and references the runtime builder component. The project still does **not** contain production PBR models/textures, ten authored room scenes, real card-face assets/animations, Unity Android export, or a verified Unity build. The current Android app continues to build independently.

## Next migration gates

1. Open this folder with the pinned Unity editor and generate/validate the project metadata.
2. Add a minimal playable test scene and URP pipeline assets; validate on Android hardware.
3. Build Unity as an Android library and integrate it behind a feature flag in the Kotlin host.
4. Port room/table/card presentation, then connect it to the existing game state contract.
5. Only after device tests pass, switch the default gameplay renderer and retire the OpenGL renderer.
