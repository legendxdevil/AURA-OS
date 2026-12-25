# How a request moves through AURA

The preview is an Android application with a private reader process. The proposed PixelOS product includes the app as a non-privileged package. Android owns permissions, screen lock, app roles and Quick Settings placement.

Known commands use fixed rules. Validate any model suggestion locally and keep Android in charge of unlocking. Speaker similarity alone cannot authorize an action. Preserve platform permissions and thermal safeguards. AURA avoids root and integrity manipulation.

Use Material 3 for new screens. Measure performance and power on a separate test device before claiming improvements. Host tests, emulator checks and physical measurements answer different questions.

```mermaid
flowchart TD
    A["Typed text"] --> C["Review draft"]
    B["On-device dictation"] --> C
    C --> D["Ask AURA"]
    C --> E["Explicit sharing or online request"]
    D --> F["Parse supported requests"]
    F --> G["Time and battery"]
    F --> H["Private notes"]
    F --> I["Shortcut or mixed plan"]
    F --> J["Unknown input"]
    G --> K["Private Binder reader"]
    K --> L["JNI and C++ checks"]
    H --> M["Unlock check and encrypted storage"]
    I --> N["Review each action"]
    N --> O["Recheck availability and open screen"]
    J --> P["Clarify or show a tappable suggestion"]
    E --> Q["Review destination and text"]
    Q --> R["Android chooser or HTTPS relay"]
```

## Execution boundaries

- [MainActivity](../android/app/src/main/java/dev/aura/os/MainActivity.kt) coordinates the draft, confirmation dialogs and service connection. It discards pending plans on pause and uses a generation counter to ignore stale reader replies.
- [TaskPlan](../android/app/src/main/java/dev/aura/os/TaskPlan.kt) accepts a small grammar of complete, distinct steps. [DeviceActions](../android/app/src/main/java/dev/aura/os/DeviceActions.kt) maps an enum to a fixed Android destination and rechecks availability. Free-form model text cannot choose a component or shell command.
- [AuraService](../android/app/src/main/java/dev/aura/os/AuraService.kt) runs in the private `:reader` process. Binder caller and lock checks protect the two reads. The [JNI bridge](../android/app/bridge.cpp) connects them to [C++ policy](../core/policy.cpp). The host harness also simulates unsupported device actions. A simulated policy result alone cannot operate a phone.
- [LocalVault](../android/app/src/main/java/dev/aura/os/LocalVault.kt) keeps notes and speaker profiles in separate encrypted files. The follow-up state holds a label and reads its current value. A note value is displayed as data.
- The ordinary suggestion classifier, debug INT4 experiment and ECAPA speaker model have separate roles. Only the first can suggest a supported command to review. The INT4 lab displays a label. ECAPA estimates speaker similarity.

## Voice and resource use

The wake service starts from a visible, user-initiated session. It checks 20 ms frames for energy and compares phrase timing before running speaker inference. Duplicate filtering and a per-session inference budget reduce repeated checks. A successful match posts an expiring notification. Opening it routes through Android's unlock flow.

The native inference budget admits one active session per app process. It compares available memory to Android's low-memory threshold, pauses new sessions under pressure and selects one or two worker threads. The microphone path checks battery and temperature separately. The current values are hypotheses for measurement on the Redmi.

## From repository to product

1. Host CI exercises policy, input validation, mocked provider calls and ROM fixtures.
2. Android CI builds debug and unsigned release APKs, tests the debug build on an API 35 emulator and stages the release app with reviewed product definitions.
3. A dedicated Linux host must supply the reviewed Android checkout and vendor inputs. The [engineering workflow](../.github/workflows/rom-engineering.yml) can run preflight and request images and a full OTA.
4. A separate release review must establish signing, device compatibility, boot, recovery, licensing and update behavior. The current preview does not replace SystemUI or register a service in system_server.

[Security model](../SECURITY.md) · [Model experiments](MODELS.md) · [ROM procedure](ROM.md)
