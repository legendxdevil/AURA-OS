# Changelog

These entries track engineering previews. See [current verification](docs/STATUS.md) for the latest results.

## 0.13-dev

- Added conversational note commands, short-lived recall, model memory checks and a Quick Settings placement request.
- Evaluated INT4 calibration and documented incorrect suggestions.

## 0.12-dev

- Added the debug INT4 intent lab and replay checks.

## 0.11-dev

- Integrated ECAPA speaker comparison and ran SmolLM2 LoRA training.

## 0.10-dev

- Added bounded wake phrase matching, multi-step planning, reviewed sharing and optional relay access.

## 0.3 through 0.9

- Developed confirmed shortcuts, an early classifier, offline speech, timing checks, camera controls, assistant and tile entry points.
- Verified the [pinned ARM64 kernel build](https://github.com/legendxdevil/AURA-OS/actions/runs/51621366269) with LLVM 18. The build checked the image format and compression. Boot and power measurements remain unverified.

[Archived engineering notes and CI links through 0.10-dev](https://github.com/legendxdevil/AURA-OS/blob/7a9f2c2e1c0a1c8c2b20c43807fda3e1a76dac52/docs/HISTORY.md)

## 0.2 source preview

- Added Material 3 device panel, private AIDL reader and JNI link to the shared policy.
- Added optional ROM import template and deferred validation plan. No Android build or tests run.

## 0.1 engineering preview

- Added C++17 parser and policy with simulated state checks.
- Added read-only source inventory and Python fixture tests.
- Added Soong definitions and a GitHub Actions host test workflow.
- Verified locally with 2,342 C++ assertions and the Python fixture suite. Android integration remains pending.
