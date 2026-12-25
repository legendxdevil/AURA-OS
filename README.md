![AURA OS · Offline-first assistant for the Redmi Note 10 Pro](docs/assets/aura.svg)

# AURA OS

PixelOS-based Android project for Redmi Note 10 Pro (sweet) with offline Hinglish commands, encrypted notes and experimental on-device voice matching. APK preview available.

**0.13-dev** · [Try the Android preview](docs/GETTING_STARTED.md) · [Build results](docs/STATUS.md) · [Architecture](docs/ARCHITECTURE.md) · [Roadmap](docs/ROADMAP.md)

> [!IMPORTANT]
> The Android app runs on an API 35 emulator. The PixelOS product is still in development. **No flashable ROM or OTA has been verified.** Keep the stock, locked daily phone unchanged. Use a disposable emulator or a separate test device.

## What AURA does

Type `time phir camera kholo`. AURA shows a two-step plan. You can read the time, discard the second step or confirm opening the camera. Saving a picture takes a separate tap on **Shutter**.

The goal is to make common phone tasks work locally on the Snapdragon 732G while keeping the user in control of the microphone, camera and network. The current implementation uses a Material 3 app, Android system entry points and a native command policy. The ROM work prepares that app for inclusion as an ordinary product package.

| Try this | What happens |
|---|---|
| `time aur battery` | Reads the clock and charge level together. |
| `wifi settings kholo` | Offers to open Wi-Fi settings. You choose any changes. |
| `remember city as Jaipur` | Shows the label and value for confirmation before saving locally. |
| `phir batao` | Reads that entry again within 90 seconds in the same session. |
| `याद है city` | Reads the saved value by label after reopening the app. |
| `forget city` | Asks before deleting the entry. |
| `play store kholo` | Offers to launch Google Play if installed and available. |

[Full command guide and limits](docs/GETTING_STARTED.md) · [Privacy and permissions](SECURITY.md)

## What has been tested

| Area | Evidence | Remaining validation |
|---|---|---|
| Android | [Debug and unsigned release builds, unit tests and API 35 emulator](https://github.com/legendxdevil/AURA-OS/actions/runs/51734475719) | Physical camera, microphone, battery and thermal tests |
| Voice | Local ECAPA model ran on an emulator test tensor. Wake sessions last up to one minute. | Owner rejection, other speakers and replayed recordings on the external Redmi |
| AI | [SmolLM2 LoRA training](https://github.com/legendxdevil/AURA-OS/actions/runs/51724388189) and [calibrated INT4 experiment](https://github.com/legendxdevil/AURA-OS/actions/runs/51730886648) | The debug lab only displays a label. Incorrect suggestions remain. |
| PixelOS | [Host and packaging checks](https://github.com/legendxdevil/AURA-OS/actions/runs/51734475721), product files and revision manifest | Full source build, signing, boot, recovery and OTA |
| Cloud | Optional HTTPS relay tested with simulated OpenAI and Anthropic responses | Live provider testing requires a private relay and authorized API access |

Voice matching can trigger an expiring notification. Android handles unlocking. Local commands need no cloud account. The project avoids root and integrity spoofing. Play Integrity compatibility remains unverified.

## Find the right artifact

Open the [verified Android run](https://github.com/legendxdevil/AURA-OS/actions/runs/51734475719) with repository access and scroll to **Artifacts**. If the artifacts have expired, use the [Android preview workflow](.github/workflows/android.yml) to create a fresh build.

| Artifact | Intended use |
|---|---|
| [AURA-preview-apks](https://github.com/legendxdevil/AURA-OS/actions/runs/51734475719/artifacts/17829095745) | Use `debug/app-debug.apk` on an emulator. The unsigned release APK is an input for the Android product build. |
| [AURA-sweet-product-inputs](https://github.com/legendxdevil/AURA-OS/actions/runs/51734475719/artifacts/17827849433) | Product definitions, app, revision pins and checksums for a dedicated build host. Keep this ZIP out of recovery. |

## Help build AURA

Start with the [open issues](https://github.com/legendxdevil/AURA-OS/issues). The project needs help finding a no-cost build host, validating the sweet device tree and measuring voice and battery performance on a separate handset.

| Area | Work to pick up |
|---|---|
| Build and device | [Find a no-cost Linux build host for the PixelOS product](https://github.com/legendxdevil/AURA-OS/issues/1) · [Validate sweet device trees, regional variant and firmware](https://github.com/legendxdevil/AURA-OS/issues/2) · [Establish a Snapdragon 732G kernel baseline before tuning](https://github.com/legendxdevil/AURA-OS/issues/3) |
| Offline assistant | [Improve offline INT4 intent coverage for Hindi and Hinglish](https://github.com/legendxdevil/AURA-OS/issues/4) · [Measure false accepts and rejects for owner voice matching](https://github.com/legendxdevil/AURA-OS/issues/5) · [Profile low-power wake phrase detection under screen lock](https://github.com/legendxdevil/AURA-OS/issues/6) |
| Android and testing | [Validate Quick Settings and assistant entry through SystemUI](https://github.com/legendxdevil/AURA-OS/issues/7) · [Benchmark battery drain, RAM and temperature on the external Redmi](https://github.com/legendxdevil/AURA-OS/issues/8) · [Improve Material 3 accessibility and Hindi layout](https://github.com/legendxdevil/AURA-OS/issues/9) · [Recruit Redmi Note 10 Pro volunteers for APK-only testing](https://github.com/legendxdevil/AURA-OS/issues/10) |

[Report a bug, suggest a feature or share a device test](https://github.com/legendxdevil/AURA-OS/issues/new/choose) · [Project mark](docs/assets/aura-mark.svg)

## Build and contribute

Run the host checks from the repository root on Linux with Python 3.11 and a C++17 compiler.

```sh
sh run-tests.sh
```

| Directory | Start here |
|---|---|
| [android](android/README.md) | Kotlin, Compose, CameraX, AIDL, JNI and the Soong app import |
| [core](core/policy.cpp) | C++ command parsing and policy decisions |
| [training](training/README.md) | Datasets, training, quantization and model checks |
| [gateway](gateway/README.md) | Optional single-user API relay |
| [device](device/sweet.lock.json) and [tools](tools/rom_build.py) | Pinned Redmi inputs and build checks |
| [tests](tests/emulator.py) | Host fixtures and disposable emulator scenarios |

The standard GitHub runner [measured 8.32 GB RAM and 13.08 GB free space](https://github.com/legendxdevil/AURA-OS/actions/runs/51733193656). The clean Android build plan calls for 64 GB RAM and 400 GB free storage. See the [ROM build guide](docs/ROM.md) before syncing sources.

[Engineering decisions](docs/DECISIONS.md) · [Model measurements](docs/MODELS.md) · [Contributing](CONTRIBUTING.md) · [Changelog](CHANGELOG.md)

## Attribution and distribution

AURA OS is an independent project maintained in [legendxdevil/AURA-OS](https://github.com/legendxdevil/AURA-OS). PixelOS, Android, Xiaomi and the upstream model projects retain their own names and terms. Original AURA OS code is licensed under the [Apache License 2.0](LICENSE), subject to any file-specific terms. See [NOTICE](NOTICE). Check the [dependency and distribution notes](docs/COMPONENTS.md) before sharing code, weights or binaries.
