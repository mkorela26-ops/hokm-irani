# Unity cloud validation

This branch contains a dedicated GitHub Actions workflow for validating the Unity client without changing `main`.

## Workflow

- Workflow: `.github/workflows/unity-cloud-validation.yml`
- Unity project path: `UNITY_CLIENT/`
- Detects the exact Unity Editor version from `ProjectSettings/ProjectVersion.txt`.
- Runs Unity EditMode and PlayMode tests with GameCI.
- Builds an Android player after tests pass.
- Uploads test results and the Android build as GitHub Actions artifacts.

## Current repository blocker

At the time this workflow was added, the Unity client source exists under `UNITY_CLIENT/Assets/`, but the following Editor-generated project files are absent:

- `UNITY_CLIENT/ProjectSettings/ProjectVersion.txt`
- `UNITY_CLIENT/Packages/manifest.json`

The workflow intentionally stops in the preflight job until these files are committed. Do not hand-author Unity-generated project metadata. Open the complete project with its intended Unity Editor version and commit the generated `ProjectSettings/` and `Packages/manifest.json` folders.

The README in this branch describes Unity 6 LTS. A separate local ZIP was reported as Unity 2022.3.47f1, but that ZIP is not present in this repository snapshot. The workflow therefore detects the version from the actual committed project rather than assuming either version.

## One-time GitHub setup

Add a valid Unity license to:

**Repository Settings → Secrets and variables → Actions → New repository secret**

- `UNITY_LICENSE` — required for GameCI activation.
- `UNITY_EMAIL` and `UNITY_PASSWORD` — only if the selected Unity licensing method requires them.

Never put license contents or account credentials in source files or chat messages. Use repository secrets only.

## Important limits

A passing headless PlayMode test does not certify visual quality, touch usability, device performance, multiplayer reliability, or store readiness. The Android artifact is a CI build, not a device-tested release. Those require separate acceptance testing on real Android devices and backend environments.
