# Try AURA on an emulator

Use a disposable x86_64 Android API 35 emulator for the first run. The app targets API 35, supports API 31 and above, and packages arm64-v8a and x86_64 native code. The verified test environment is API 35 x86_64. Root and bootloader changes are unnecessary for the app.

## Install the preview

1. Open [Android preview](https://github.com/legendxdevil/AURA-OS/actions/workflows/android.yml) with repository access. Choose a successful run on main and download **AURA-preview-apks**. The workflow retains APKs for seven days. If necessary, run the workflow again.
2. Extract the archive. Use `debug/app-debug.apk`. The unsigned release APK goes into a product build.
3. Start the emulator. From the extracted directory, list devices and substitute the actual emulator serial in both commands below. The explicit serial keeps the test off any attached phone.

```sh
adb devices
adb -s emulator-5554 install -r debug/app-debug.apk
adb -s emulator-5554 shell am start -W -n dev.aura.os/.MainActivity
```

The first screen says **Device check**. Tap **Time** and **Battery**. You can use both without granting camera or microphone access. If an older preview uses a different debug signing key, use a fresh emulator to preserve the old installation and its local data.

## Try a complete conversation

| Input | Expected behavior |
|---|---|
| `remember city as Jaipur` | Review the label and tap **Save entry**. This can replace the existing value. |
| `phir batao` | Re-read the last saved or recalled label within 90 seconds. |
| `recall city` | Retrieve Jaipur after restarting the app. |
| `yaad rakho city = New Delhi` | Review the replacement and cancel to keep Jaipur. |
| `forget city` | Tap **Confirm deletion** to remove that entry. |
| `recall city` | Expect a missing-entry message. |

The short-lived reference clears on pause. Text-command confirmations expire after 30 seconds. **Memory** also offers direct editing, single deletion and an erase-all dialog. Each notebook supports up to 32 entries. Labels are limited to 40 characters and values to 160. Use sample data only.

## Device commands

Type a command, then tap **Ask AURA**. These examples use the [shortcut grammar](../android/app/src/main/java/dev/aura/os/Capabilities.kt).

| Command | Destination |
|---|---|
| `display settings` | Display preferences |
| `battery settings kholo` | Battery saver preferences |
| `wifi settings` | Wi-Fi settings |
| `bluetooth settings kholo` | Bluetooth settings |
| `camera kholo` | CameraX preview |
| `open play store` | Installed Play Store app |

A shortcut asks for confirmation before opening a destination. It can be unavailable if the device is locked, a hardware feature is missing or no app handles the request. The camera offers lens switching, flash where supported and a 3, 5 or 10 second timer. Tap **Shutter** to save a JPEG under Pictures/AURA. Actual capture and saving still need physical testing.

For a plan, try `battery phir time batao aur camera kholo`. The planner accepts two to four distinct supported clauses. Read-only combinations can run together. A mixed plan shows each step in order. Tap **Discard steps** to stop. Leaving AURA clears the list. Unsupported plans do not execute a recognized prefix.

## Optional controls

- **Speak** uses a compatible on-device language service. Choose English (India) or Hindi, grant the microphone permission and tap again. Check the transcript before submitting. The optional fresh code checks spoken words. A missing offline service leaves typing available.
- **Wake phrase** → **Check model** runs a tensor check without a recording. For private enrollment and owner, outsider and replay trials, follow [voice testing](MODELS.md). A wake session stops after one minute or earlier using **Stop listening**. Android controls lock-screen dismissal.
- **Add Quick Settings tile** requests placement through SystemUI on Android 13 and later. On earlier versions, edit Quick Settings manually. Assistant role selection is optional and depends on the system.
- **Intent lab** appears in debug builds containing the research assets. Try `time batao` and tap **Run INT4**. A limited vocabulary and extra checks can cause a refusal. The label cannot trigger an action.
- **Share prompt** opens a text preview before the Android share sheet. **Ask online** uses a separate [private HTTPS relay](../gateway/README.md). Both are optional.

[Return to overview](../README.md) · [Build from source](../android/README.md) · [Security](../SECURITY.md)
