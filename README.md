# AURA OS | Engineering preview 0.13-dev

AURA targets a separate Redmi Note 10 Pro. The repository contains an Android app, native command policy, device source pins and PixelOS product staging tools. **The product inputs are not a flashable ROM.** Keep the stock personal phone out of all integration tests.

## 0.13-dev

[Runner measurements](https://github.com/legendxdevil/AURA-OS/actions/runs/51733193656) show that the standard runner cannot hold the full PixelOS checkout. [Dedicated host setup and build gates](docs/ROM.md) describe the private runner workflow. There is no verified installable ROM yet.

The preview adds a Quick Settings tile request, adaptive native model scheduling and confirmed note changes. Try `remember city as Jaipur` and confirm. Follow up with `phir batao` within 90 seconds or use `recall city` later. Use `forget city` to review the single deletion. The temporary reference clears on pause. Save and delete prompts expire after 30 seconds. AURA sends no notes to the cloud automatically.

## What runs

The Material 3 panel can read time and battery through a private Binder service and JNI. The [API 35 emulator run](https://github.com/legendxdevil/AURA-OS/actions/runs/51721096496) installed a fresh debug APK and exercised both buttons. The same run packaged an unsigned release APK for the staged product. See [ROM staging](docs/ROM.md) for requirements.

Six shortcuts, Quick Settings, on-device dictation, CameraX and an assistant entry are implemented. Runtime coverage on the Redmi remains pending. Dictation requires permission and a compatible offline speech engine. There is no voice unlock. Local suggestions use an integer classifier. [Model results and private voice tests](docs/MODELS.md) cover the separate pretrained LoRA experiment and the Android speaker filter.

## CI order

1. Compile native and Android code, run JVM tests and inspect both ABI payloads.
2. Download the same run's APK into a clean API 35 emulator. Check launcher, time and battery.
3. If both jobs pass, stage the release APK with the pinned product, a dependency manifest and SHA-256 checksums.
4. Keep kernel and vendor verification separate. A successful app build cannot establish ROM bootability.

## Host verification

Run `sh run-tests.sh` on Linux or WSL with Python 3.9+ and g++ with C++17. The runner builds in a temporary directory. The optional Android.bp declares a static library and a host test for a future Android checkout. Soong integration has not been run.

## Host policy examples (simulated inputs only)

The parser handles a fixed set of Roman Hinglish and English commands. See core/policy.cpp for the exact grammar. Unknown input, negation or multiple actions fall back to clarification except for the explicit preview-only phrase. The policy returns a decision. It never controls hardware. No private data is collected.

| Example | Expected with permission and owner match |
|---|---|
| hey aura battery kitni hai | Allow while locked |
| 5 minute ka timer lagao | Allow while locked |
| camera kholo lekin photo mat lena | Unlock for preview |
| 5 second baad photo lo | Unlock then confirm |
| brightness 30% karo | Unlock |
| light kam karo | Clarify |

State flags are mock inputs for testing. Bind them to trusted Android services before connecting any executor. Never accept identity, permission, confirmation, input mode or lock state from a model or external caller. Bind one-shot confirmation to the exact request and active user, expire it, and recheck at execution time. Voice matching only filters input. It must never unlock the phone.

## Source inventory

Run `python3 tools/preflight.py /path/to/android --device sweet` against a local synced tree. Missing entries produce null and incomplete inventories exit 2. The tool uses an assumed Xiaomi SM6150 layout and simple literal Makefile assignments. Missing files can also indicate a different layout. It does not evaluate Make, identify dirty checkouts, audit binaries or certify compatibility. Fixture tests use synthetic files.

## Project handoff
See [engineering status](docs/STATUS.md) for UI decisions, next steps and unverified dependencies.
The [host workflow](.github/workflows/host-tests.yml) runs the test script on pushes, pull requests and manual dispatch.

## Project documentation

- [Roadmap](docs/ROADMAP.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Decisions](docs/DECISIONS.md)
- [Changelog](CHANGELOG.md)
