# Engineering archive through 0.10-dev

These snapshots describe earlier revisions. For current results and open issues, see [engineering status](STATUS.md).

## Product decisions
- Build a PixelOS-based ROM for a separate test phone. The personal locked Redmi is out of scope. The family is confirmed. The regional model and firmware remain unknown.
- No root, integrity overrides or cloud activity by default.
- Use Android Material Design 3 for AURA surfaces. Use Jetpack Compose Material 3 for new app screens where supported by the target branch. Keep SystemUI changes compatible with the existing framework.
- Measure startup, frame timing and peak memory on target hardware before claiming performance improvements.

## 0.10-dev

[Android build and emulator run](https://github.com/legendxdevil/AURA-OS/actions/runs/51714198822) passed on the API 35 emulator with debug and release artifacts and product staging. Tests covered local reads, encrypted note restart and removal, canceling sharing, discarding a camera step after a time read, opening wake settings without granting mic access, canceling a cloud preview and launching ACTION_ASSIST without executing caller text.

- Exact offline plans accept two to four supported steps. Time and battery can be read together. A mixed plan requires individual taps. Leaving clears remaining steps.
- Three user-started samples create an encrypted acoustic template. A one-minute microphone foreground service uses an experimental match to post a notification. No automatic action, voice unlock, verified speaker identity or hardware DSP claims. Test real speech, false triggers, replays, power, screen lock and thermal behavior on the external handset.
- The [relay](../gateway/README.md) uses optional OpenAI and Anthropic APIs. Local tests use mock upstream replies. Live credentials, hosting and billing are outside the app. No paid requests were made.
- Android can offer the assistant role with user consent. Product staging checks the reviewed unprivileged module. The engineering build requests productimage and checks for the installed APK. Actual Soong, role grant, PixelOS framework and hardware validation are pending.
- The [training experiment](../training/README.md) compares base, tuned and reloaded scores offline. Only synthetic weights are available for the automated run. No licensed FunctionGemma adapter has been installed.

## Earlier AI preview

- [Android integration](https://github.com/legendxdevil/AURA-OS/actions/runs/51636981617) passed for debug and release builds, unit tests, API 35 emulator and staging. The emulator exercised time, battery, saving a note, process restart, recall, deletion and canceling a share preview. Ask now dismisses the keyboard.
- Open Memory to save a label such as city. Type `recall city` or `yaad hai city`. The notebook stores up to 32 entries, encrypted with an Android Keystore key. Sharing requires reviewing the draft and choosing a recipient. No API integration or automatic model response is included.
- The optional foreground spoken challenge checks a new four-digit prompt after tapping Speak. It checks the transcript only. It cannot identify the speaker or prevent adaptive replay. Device unlock and action confirmation remain required.
- [Local classifier](https://github.com/legendxdevil/AURA-OS/actions/runs/51632734830) reproduced 11 correct supported suggestions, four correct refusals, five abstentions and zero incorrect suggestions on 20 authored examples. This replaces trigram matching for suggestions.
- [Training loop](https://github.com/legendxdevil/AURA-OS/actions/runs/51635427800) now scores exact generated calls and checks all error categories. The random fixture produced 20 malformed outputs. Only the pipeline and deterministic scorer are validated.
- See [training notes](../training/README.md) for the private speaker benchmark. Only numeric fixtures have been tested. SpeechBrain extraction, field error rates, Android speaker inference, always-on wake, licensed FunctionGemma training and provider round trips remain open.

## Current evidence

- [Android build and integration](https://github.com/legendxdevil/AURA-OS/actions/runs/51620167868) passed with fresh debug and release artifacts. The API 35 x86_64 emulator opened AURA and successfully read time and battery. Product staging checked nine files. It has no boot image.
- [Redmi inputs](https://github.com/legendxdevil/AURA-OS/actions/runs/51574412717) passed configuration checks. [Vendor revisions](https://github.com/legendxdevil/AURA-OS/actions/runs/51574412734) were accessible. The original product's stock overrides are omitted from the generated copy. The inherited framework and proprietary components still need an audit.
- [Synthetic training](https://github.com/legendxdevil/AURA-OS/actions/runs/51570360910) covers the LoRA loop on random fixture weights. No production model accuracy was measured.

## Still open

A complete PixelOS checkout, Soong packaging, platform security review and a physical test build are outstanding. The service is private to the app. No system_server registration. Real voice, standby, camera and OTA coverage remain pending.


When a change lands, record what ran, the outcome and the next unresolved dependency. Keep checkpoints short. Do not commit personal recordings, credentials, private keys or generated ROM images.

## 0.3
The v0.2 build passed after aligning Java and Kotlin on 17. Added runtime feature and handler checks, six user-confirmed shortcuts and an optional Quick Settings launcher tile. No setting is changed by the shortcut. Physical-device tests remain outstanding.

## 0.4
The 0.3 debug build and automated checks passed. Added an offline, character-trigram similarity model for eight local intent suggestions. A prediction requires an explicit tap. FunctionGemma training and mobile inference are still pending. This baseline does not measure real speaker accuracy.

### Validation checkpoint
- 0.2 JVM target fixed, [CI passed](https://github.com/legendxdevil/AURA-OS/actions/runs/51567810314).
- 0.3 [CI passed](https://github.com/legendxdevil/AURA-OS/actions/runs/51568648107).
- 0.4 local suggestions [CI passed](https://github.com/legendxdevil/AURA-OS/actions/runs/51569293826).
- 80 authored training fixtures and experimental LoRA entry point. Local dataset checks passed. A licensed checkpoint and training environment are still needed before actual model validation.

## 0.5
External test model confirmed as Redmi Note 10 Pro. Region and model number unknown. Tap-to-talk uses Android on-device speech when available with typed fallback. Confirm by tapping after reviewing text. No user audio saved by AURA, no automatic voice actions, no speaker verification and no wake word. Test these on target hardware before enabling any always-on mode.

## 0.6
Voice sessions use a maximum of 12 seconds, reduced to 6 during Battery Saver, moderate heat or low charge. Severe heat stops listening. A 5% or lower unplugged battery permits typing only. Thresholds are design choices. Energy savings have not been measured.

## 0.7
CameraX preview with explicit shutter, optional flash, lens switch and timer. Check lock, permission and resumed state at capture. Hardware and media saving remain unverified. Other native app integrations remain open.

## 0.8
System-facing entry through ACTION_ASSIST and Quick Settings. Locked entry requires Android keyguard dismissal. Actual routing and availability depend on PixelOS configuration. No SystemUI replacement or hotword service yet.

## 0.9 kernel inputs
See device/sweet.lock.json. The source branch uses sweet_defconfig, arm64 and non-A/B updates. The board declares vendor patch level 2023-11-01. Verify actual security backports. Review lpm_levels.sleep_disabled=1 against runtime idle traces before changing anything. Four GitLab branch heads match their pins. Binary content and redistribution rights remain unverified. No device firmware selected, no vendor approval, no kernel or boot image released.

Kernel configuration generated on [CI](https://github.com/legendxdevil/AURA-OS/actions/runs/51573221236). This validates selected config flags only. Vendor inventory job reports reachability independently of release readiness. Never interpret inventory success as authorization or binary validation.

### ARM64 compile checkpoint

[Redmi kernel build 51621366269](https://github.com/legendxdevil/AURA-OS/actions/runs/51621366269) built the pinned upstream kernel at b4101cc19e3b8d9a41d923d1366aa8beb8f60de0 with LLVM 18. The release string was 4.14.357-openela-VantomKernel. The build verified gzip integrity, ELF machine AArch64 and the ARM64 Image header. The observed compressed-image SHA-256 was fa3a23f1fb46eee57a3a2397233f514d6bea4b0a2e506c16ff3cf154458c64d5. Rebuild timestamps can change this digest.

The workflow retained diagnostics only. This is baseline compilation evidence, not a tuned or boot-tested kernel. Device trees, modules, boot partitions, signing, firmware, actual power measurements and full ROM integration remain unverified.
