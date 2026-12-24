# AURA engineering status

## Product decisions
- Build a PixelOS-based ROM for a separate test phone. The personal locked Redmi is out of scope. The sweet profile is provisional.
- No root, integrity overrides or cloud activity by default.
- Use Android Material Design 3 for AURA surfaces. Use Jetpack Compose Material 3 for new app screens where supported by the target branch. Keep SystemUI changes compatible with the existing framework.
- Measure startup, frame timing and peak memory on target hardware before claiming performance improvements.

## Working today
Host C++ policy and Python checkout inventory. Run sh run-tests.sh from the root. CI uses the same command. It only checks simulated inputs and fixtures. No device, secrets, ROM build or model downloads are required.

## Android 0.2 source added
Material 3 launcher, private AIDL reader, native policy bridge and product import template. Only unlocked time and battery reads are wired. Build and tests deferred to the end. No system_server registration yet.

## Next change
Design a per-user capability registry and trusted SystemUI integration. Keep the private reader inaccessible to external callers. Require a separately authorized, audited interface before adding writes.

## Still open
Identify the external target and pin compatible device, kernel and vendor revisions. Audit source and binaries before integration. Validate Soong, camera, offline voice, standby consumption and signed updates separately.

## Update discipline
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
See device/sweet.lock.json. The source branch uses sweet_defconfig, arm64 and non-A/B updates. The board declares vendor patch level 2023-11-01. Verify actual security backports. Review lpm_levels.sleep_disabled=1 against runtime idle traces before changing anything. Four GitLab vendor dependencies remain unverified. No device firmware selected, no vendor approval, no kernel or boot image released.

Kernel configuration generated on [CI](https://github.com/legendxdevil/AURA-OS/actions/runs/51573221236). This validates selected config flags only. Vendor inventory job reports reachability independently of release readiness. Never interpret inventory success as authorization or binary validation.
