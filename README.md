# AURA OS | Engineering preview 0.4

Target is an external test handset. Redmi Note 10 Pro sweet is a provisional reference. No phone, USB, root, flash, cloud key or microphone is required. This package contains source modules only. It has no boot image or installer.

## Android source preview

[Android integration notes](android/README.md) cover the Material 3 time and battery panel, private Binder service, JNI adapter and optional product import. Debug builds and host checks passed for 0.2 through 0.4. Device validation is pending. The panel now supports six confirmed shortcuts, a Quick Settings tile and local intent suggestions. Voice is disconnected. See [training preparation](training/README.md) for FunctionGemma status.

## Host verification

Run `sh run-tests.sh` on Linux or WSL with Python 3.9+ and g++ with C++17. The runner builds in a temporary directory. The optional Android.bp declares a static library and a host test for a future Android checkout. Soong integration has not been run.

## What the core does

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

## Integration order

1. Confirm external model before device-specific work. Match manifest, device, common, kernel and vendor commits. Review source and bundled binaries for root or integrity overrides. Exclude those features.
2. Add a signature-protected Binder adapter with separate inference worker and test against a virtual Android target. Integrate read-only time and battery first.
3. Add lock-state transitions, permission revocation, cancellation and duplicate prevention tests. Implement timer and torch with limits and automatic shutoff.
4. Benchmark offline speech, owner matching and restricted model outputs separately. Require measured battery data before hands-free mode. Keep a button fallback.
5. Build a matching baseline, then validate hardware and signed updates on the separate handset. Keep the personal phone out of all tests.

## Project handoff
See [engineering status](docs/STATUS.md) for UI decisions, next steps and unverified dependencies.
The [host workflow](.github/workflows/host-tests.yml) runs the test script on pushes, pull requests and manual dispatch.

## Project documentation

- [Roadmap](docs/ROADMAP.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Decisions](docs/DECISIONS.md)
- [Changelog](CHANGELOG.md)
