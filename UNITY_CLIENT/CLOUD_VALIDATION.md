# Unity cloud validation

This branch is isolated from `main`. All Unity validation work must remain on
`feature/unity-cloud-validation` until the owner reviews the results.

## Workflow

- Workflow: `.github/workflows/unity-cloud-validation.yml`
- Unity project path: `UNITY_CLIENT/`
- Editor version currently declared: **6000.0.58f1 (Unity 6)** in
  `ProjectSettings/ProjectVersion.txt`.
- Package manifest currently declares URP 17.0.3 and Unity Test Framework 1.4.5.
- CI preflight checks the version file and package manifest.
- CI runs .NET core tests, Unity EditMode/PlayMode tests, then an Android build.
- Successful jobs upload test/build artifacts.

## Current state (2026-12-19)

The branch now contains the minimum version and package-manifest files required
for preflight. The latest recorded workflow run (#7) reports:

- .NET core rules tests: **passed**.
- Unity project preflight: **passed**.
- Unity EditMode/PlayMode: **not run** — the required `UNITY_LICENSE` secret
  was missing.
- Android Unity build: **skipped** because the Unity test job did not pass.
- No APK artifact was produced.

The repository has a Unity runtime assembly, EditMode rule tests, and a
PlayMode smoke-test assembly covering 52-card distribution, four 13-card hands,
13-trick hand completion, and a three-hand match lifecycle.

## Required Editor validation

The committed `ProjectVersion.txt` and `Packages/manifest.json` are the
minimum CI bootstrap files; they are **not proof that Unity Hub/Editor has
opened and serialized the project**. A machine with Unity Hub and Editor
6000.0.58f1 must open `UNITY_CLIENT/`, allow Package Manager resolution,
resolve all C# compile errors, generate the remaining `ProjectSettings/`
files and `.meta` files, create the starter scene using
`Hokm Irani > Create Starter 3D Scene`, then commit those Editor-generated
files to this branch. Do not fabricate Unity GUIDs or claim Editor validation
without an actual Editor run.

## One-time GitHub setup

In repository **Settings → Secrets and variables → Actions → New repository
secret**, add:

- `UNITY_LICENSE` — required for GameCI activation.
- `UNITY_EMAIL` and `UNITY_PASSWORD` — only if the selected Unity licensing
  method requires them.

Never put license contents or account credentials in source files or chat.

After adding the secret, open **Actions → Unity Cloud Validation → Run
workflow** (or push a commit to this branch). Confirm the Unity tests pass
before expecting the Android build job to run.

## Important limits

A passing headless PlayMode test does not certify visual quality, touch
usability, device performance, multiplayer reliability, or store readiness.
The Android artifact is a CI build, not a device-tested release. Those require
separate acceptance testing on real Android devices and backend environments.
