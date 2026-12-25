# AURA OS engineering status

**0.13-dev** · [Overview](../README.md) · [Next milestones](ROADMAP.md)

The current testable deliverable is an Android preview. The product archive supplies inputs for a PixelOS build. Neither archive can be flashed as a ROM.

| Check | Result and scope |
|---|---|
| [Host checks](https://github.com/legendxdevil/AURA-OS/actions/runs/51734475721) | Passed command policy and fixture checks, including 12 ROM tooling tests. |
| [Android CI](https://github.com/legendxdevil/AURA-OS/actions/runs/51734475719) | Built debug and unsigned release APKs, ran unit tests, staged product inputs and exercised the app on an API 35 emulator. |
| [Training](https://github.com/legendxdevil/AURA-OS/actions/runs/51724388189) and [calibration](https://github.com/legendxdevil/AURA-OS/actions/runs/51730886648) | LoRA training ran. Calibrated INT4 scored 105/124 on CPU development examples. Only 62 prompts fit the Android vocabulary before policy checks. See [error analysis](MODELS.md). |
| [Build host preflight](https://github.com/legendxdevil/AURA-OS/actions/runs/51733193656) | Measured 2 CPUs, 8.32 GB RAM and 13.08 GB free. Insufficient for the planned full source build. |

## What the emulator establishes

The [scenarios](../tests/emulator.py) exercise time and battery, note persistence across restart, recall and deletion, cancellation of sharing and online requests, stopping a mixed plan and ignoring caller text through assistant entry. A synthetic tensor checks that the speaker model can run. The Quick Settings button can be displayed. These checks leave microphone accuracy, background power use, actual tile placement and camera capture for hardware trials.

## Open questions

The external Redmi Note 10 Pro region, model code and firmware remain pending. Full platform compilation, signing, boot, recovery, OTA and Play Integrity behavior remain unverified. A live provider round trip and reliable owner verification also require separate evidence.

[Earlier engineering records](HISTORY.md) preserve the scope and limitations of each earlier checkpoint.
