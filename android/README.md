# Android source preview

The AURA launcher uses Compose Material 3. The private :reader service handles time and battery with native policy checks. Confirmed shortcuts open settings, camera and Play Store. The on-device speech service is opt-in and transcribes to editable text. CAMERA and RECORD_AUDIO require runtime permission. Local use requires no server. Ask online sends only a reviewed prompt to a user-supplied [private relay](../gateway/README.md). The app now declares INTERNET and blocks cleartext traffic.

The system-facing entries are a user-added Quick Settings tile and an ACTION_ASSIST activity on compatible devices. Lock-screen entry renders only an unlock prompt. Only Android can dismiss the keyguard. No intent extras are processed. Use Choose default assistant to request Android's assistant role where supported. The user can decline. No framework privileges are granted by AURA.

Wake phrase is an experimental, user-started microphone foreground service with a one-minute limit. Record three examples in a quiet room. It stores encrypted acoustic features separately from notes. It checks the energy of 20 ms frames before estimating spectral features and comparing sequences using dynamic time warping. A matching phrase must also pass an offline ECAPA speaker comparison. [Enrollment and test instructions](../docs/MODELS.md) cover the experimental thresholds. They have not been calibrated on a Redmi. It can match recordings or another speaker. A match posts an expiring notification. It cannot unlock, execute a command or access the cloud. No continuous DSP support is assumed.

## Build and integration

From the repository root, run `python3 tools/speaker_model.py --android` before Gradle to stage the pinned ECAPA weights and license. The model is SHA-256 checked. Only build setup needs the download.

Use JDK 17, Gradle 8.9, Android SDK 35, CMake 3.22.1 and a compatible Android NDK. Gradle is external. No SDK or wrapper binaries are vendored. Keep both core/ and android/ in the repository layout. From the repository root, with the model staged, run the following commands.

```sh
cd android
gradle :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
```

See the [Android workflow](../.github/workflows/android.yml) for the CI environment and the [emulator guide](../docs/GETTING_STARTED.md) for example commands.

For ROM integration stage app/build/outputs/apk/release/app-release-unsigned.apk as AuraShell.apk in a dedicated product source directory. Copy rom/Android.bp.in there as Android.bp and include rom/aura.mk from the target product. The platform build must supply normal app signing. No platform UID or privileged permission is required. Do not include the import without the APK. Confirm ABI packaging, release signing, dex settings and package placement with the selected branch before release.

This is an app-scoped service intended for product inclusion. A framework service registered in system_server and external SystemUI clients are still pending. Do not expose this Binder endpoint to other applications.

## End-stage checks

Build host and Android targets. Exercise both supported actions and unknown input, check 12/24-hour formats, missing battery data, screen lock during a query, rotation, service death and large fonts. Confirm no active binding after leaving the UI. Verify ROM packaging separately. Host checks, both APK builds and [API 35 emulator scenarios](../docs/STATUS.md) passed. Handset tests remain pending.
