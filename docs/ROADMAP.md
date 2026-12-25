# Roadmap to a Redmi build

[0.13-dev evidence](STATUS.md) · [Product build guide](ROM.md)

## 1. Improve the assistant on the emulator

- Add unseen Hindi, English and Hinglish examples, especially negation, ambiguous phrasing and requests outside the supported set. Report vocabulary coverage and incorrect actions separately.
- Keep model output advisory. Require explicit confirmation for actions and preserve cancellation on lock or loss of focus.
- Check permission denial, unavailable speech services, process death, large text and screen rotation. Keep typed commands usable without a microphone.

## 2. Validate on a dedicated handset

Confirm exact model number, region, current firmware and compatibility with the pinned sweet target before selecting images. Keep the personal phone unchanged.

- Compare enrolled owner, other speakers, recordings and background speech in quiet and noisy conditions. Record false accepts, false rejects and wake latency. Keep Android unlock mandatory.
- Measure standby drain with wake disabled, then compare bounded listening sessions under the same conditions. Record peak RAM, temperature, startup time and UI frame timing. Keep continuous listening disabled pending evidence.
- Verify physical camera switching, timer, flash and JPEG output, offline language support, tile placement and assistant role behavior.

## 3. Compile the PixelOS product

Secure an authorized Linux build host with 64 GB RAM and 400 GB free. No external builder allocation is confirmed. Check the source pins, firmware dependencies and upstream identity changes. Build the product and inspect its packages, SELinux policy, signing configuration and kernel output. Keep the assistant under an ordinary app UID. Evaluate deeper SystemUI integration only for a specific feature that needs it.

## 4. Qualify a release

Test boot and recovery on the confirmed external device. Verify calls, data, Wi-Fi, Bluetooth, audio, camera, charging, encryption and sensors. Exercise signed install, update and restoration paths. Document actual Play Integrity behavior without spoofing. Review distribution rights and retain signing keys outside the repository.

Publish a device-specific release only after these checks, with hashes, supported firmware, known issues, test evidence and a recovery guide.
