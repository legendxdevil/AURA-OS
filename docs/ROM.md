# AURA engineering build | Redmi Note 10 Pro

## Current status

[Android CI](https://github.com/legendxdevil/AURA-OS/actions/runs/51630860971) built both APK variants, exercised the debug app in an API 35 emulator and verified nine staged files plus the extended manifest. The AURA-sweet-product-inputs archive contains an unsigned application and product definitions. It cannot boot a phone.

The pinned PixelOS base includes upstream identity overrides. [Isolated review](https://github.com/legendxdevil/AURA-OS/actions/runs/51629868047) tested removal across seven projects and 66 changed paths, including restoration of the platform SELinux restriction. The check looks for known markers in touched files and file names. It does not certify the framework, blobs, or Play Integrity. No actual handset has been modified.

## Before using a build host

Use a dedicated clean Linux x86_64 checkout. Plan for 64 GB RAM and 400 GB free before sync, with additional space for incremental outputs and logs. Install Android platform build prerequisites and Git Repo. No paid host was provisioned. Keep the AURA Git checkout and extracted staging archive separate from the Android tree. Do not use personal keys, personal recordings, or a daily phone.

1. From the AURA repository, run `python3 tools/rom_build.py STAGE`. Verify the artifact's workflow and source revision. Checksums detect corruption, not publisher identity.
2. Generate the local manifest with `python3 tools/rom_build.py STAGE --manifest > aura-pinned.xml`. The Android CI copy is equivalent. Use this file **instead of** sweet.xml. It includes the eight device entries plus nine platform revision constraints. The full platform still contains floating revisions.
3. In a fresh build directory initialize PixelOS-AOSP/android_manifest at the revision in device/sweet.lock.json. Place the generated XML under .repo/local_manifests and inspect the resolved manifest for duplicate projects, branch mismatches and licensing. Sync complete histories for the seven review projects. Record `repo manifest -r -o pinned.xml` outside the checkout.
4. Run `python3 tools/restore_platform.py REVIEW --source ANDROID_ROOT` from AURA with a new REVIEW directory. It computes isolated candidate changes without modifying the checkout. Review report.json and each generated diff. Do not commit the diffs or redistribute proprietary content. A clean checkout can lack parent history if cloned shallowly.
5. In the disposable checkout only, apply each reviewed removal diff to its matching repository with Git's index updated. Keep its original HEAD pinned. The build script rejects unexpected index tree IDs, unstaged changes and untracked files in the selected projects. Copy only STAGE/vendor/aura into the new checkout's vendor/aura. Check inherited product config, privileged apps, firmware provenance, vendor licenses, root, attestation and boot policy separately.
6. Run `python3 tools/rom_build.py STAGE --checkout ANDROID_ROOT` for a read-only readiness check. Missing resources or mismatched source revisions block the build. The tool checks selected paths, not the entire checkout.
7. After reviewing the source and environment, append `--build` for a local engineering attempt. The proposed target is aura_sweet-cp4a-userdebug. This invokes bootimage and systemimage only. Product discovery, the lunch combination, Soong namespace resolution and actual image compilation remain untested. No flashing, signing or OTA publishing is automated.

The Redmi regional variant and firmware still require confirmation. Review the vendor patch date and suspend behaviour before physical testing. Do not relock a bootloader against a custom image.
