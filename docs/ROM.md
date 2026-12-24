# Redmi Note 10 Pro staging

Pinned inputs are in device/sweet.lock.json. Branch observations cover the device trees, kernel and vendor references. No vendor blobs are included. The base manifest also refers to moving projects. Freeze the full synced tree before building a release.

Run python3 tools/stage_rom.py PATH_TO_PINNED_CUSTOM_SWEET_MK NEW_FOLDER --apk PATH_TO_UNSIGNED_RELEASE_APK. This reads the pinned product and creates a staging folder. With no APK argument only source preparation is checked. The generated sweet.xml is a candidate local manifest. Check duplicates against the full manifest before placing it in .repo/local_manifests. The generated vendor/aura subtree belongs under the ROM checkout root. Keep these generated files outside this Git repository.

The generated aura_sweet product omits upstream stock build identity overrides. Inherited framework code, product properties, bundled packages and binaries still need an independent audit for root and attestation overrides. Do not ship or flash this tree. Confirm regional firmware, Soong namespaces, signing keys, security patch coverage and a tested recovery path before a device trial.
