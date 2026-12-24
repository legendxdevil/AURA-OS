# AURA Android 0.2 source preview

The launcher opens a Material 3 panel. Only explicit local text or button requests for time and battery are implemented. The panel binds to a private AIDL service in the :reader process while visible. The service checks UID and keyguard state, calls the shared C++ parser and policy through JNI, then reads Android time or battery. The result is a snapshot. This preview requires an unlocked user, asks for no permissions and has no voice, network or write access.

## Deferred build and integration

Use JDK 17, Gradle 8.9, Android SDK 35, CMake 3.22.1 and a compatible Android NDK. Gradle is external. No SDK or wrapper binaries are vendored. From this directory the planned build command is gradle :app:assembleRelease. Keep both core/ and android/ in the repository layout.

For ROM integration stage app/build/outputs/apk/release/app-release-unsigned.apk as AuraShell.apk in a dedicated product source directory. Copy rom/Android.bp.in there as Android.bp and include rom/aura.mk from the target product. The platform build must supply normal app signing. No platform UID or privileged permission is required. Do not include the import without the APK. Confirm ABI packaging, release signing, dex settings and package placement with the selected branch before release.

This is an app-scoped service intended for product inclusion. A framework service registered in system_server and external SystemUI clients are still pending. Do not expose this Binder endpoint to other applications.

## End-stage checks

Build host and Android targets. Exercise both supported actions and unknown input, check 12/24-hour formats, missing battery data, screen lock during a query, rotation, service death and large fonts. Confirm no active binding after leaving the UI. Verify ROM packaging separately. No v0.2 test results have been recorded.
