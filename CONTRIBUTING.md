# Contributing to AURA OS

Start with the [architecture](docs/ARCHITECTURE.md) and [roadmap](docs/ROADMAP.md). Keep each change focused and include the behavior a user should observe.

## Verify the change

1. On Linux, install Python 3.11 and a C++17 compiler. Run `sh run-tests.sh` from the repository root.
2. For Android changes, follow the [build instructions](android/README.md) and [emulator guide](docs/GETTING_STARTED.md). Include a cancellation, locked-device or permission-denied case alongside the successful path.
3. For training changes, keep evaluation examples separate from training. Record input revision, model size, coverage, failures and the actual test hardware. Follow the [training guide](training/README.md).
4. For ROM changes, check the [pinned inputs](device/sweet.lock.json) and [build procedure](docs/ROM.md). State whether the result was a fixture test, compilation or a verified boot.

Use synthetic notes and prompts. Never commit recordings, enrollment vectors, relay tokens, provider credentials, signing keys or unreviewed binaries. Follow the [security guide](SECURITY.md) for sensitive reports.

## Submit for review

Include a short summary, reproduction steps, test results, known gaps and documentation updates. For UI changes add screenshots with sample data. Resolve failures before starting the next milestone.

## Pick a task

Check [current issues](https://github.com/legendxdevil/AURA-OS/issues) before opening a new report. Use [the issue forms](https://github.com/legendxdevil/AURA-OS/issues/new/choose) for bugs, feature proposals and APK test results. Security concerns belong in a private channel.

Submit original work under the [Apache License 2.0](LICENSE) and preserve third-party attribution. For imported changes, identify the upstream URL, revision and license. Keep proprietary firmware and model binaries out of pull requests.
