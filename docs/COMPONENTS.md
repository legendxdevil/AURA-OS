# Components and distribution

[Architecture](ARCHITECTURE.md) · [Model results](MODELS.md) · [Product build](ROM.md)

| Component | Role | Source of truth |
|---|---|---|
| Redmi Note 10 Pro, Snapdragon 732G | External target, sweet family. Regional variant and firmware pending. | [Pinned inputs](../device/sweet.lock.json) |
| PixelOS seventeen-qpr2 | Android base, device and kernel integration | [Build tooling](../tools/rom_build.py) |
| Kotlin, Compose Material 3, CameraX | UI, permissions and camera | [App dependencies](../android/app/build.gradle.kts) |
| C++17, JNI and AIDL | Native command checks and private Android reader | [Policy](../core/policy.cpp) |
| ONNX Runtime Android 1.22 | Local speaker inference | [Staging and checksum checks](../tools/speaker_model.py) |

## Model provenance

- The ECAPA speaker model derives from [SpeechBrain](https://huggingface.co/speechbrain/spkrec-ecapa-voxceleb). The [ONNX conversion](https://huggingface.co/kenrunio/transcriber-speaker-onnx/tree/4467ef1f92829ca0ff4bbdaa70d31f7d7d25c12c) is pinned. Stage the license with the model and verify its digest before building.
- The research classifier uses [SmolLM2-135M-Instruct](https://huggingface.co/HuggingFaceTB/SmolLM2-135M-Instruct/tree/12fd25f77366fa6b3b4b768ec3050bf629380bac). Keep the Apache 2.0 terms and applicable notices with redistributed assets. See [training notes](../training/README.md) for the separate FunctionGemma experiment, which requires authorized model access.
- Optional cloud requests go through a [private relay](../gateway/README.md). Users supply their own provider access. Installing a chat app does not grant API access.

## Distribution checklist

Original AURA code is licensed under [Apache 2.0](../LICENSE) unless marked otherwise. Preserve [NOTICE](../NOTICE) and applicable third-party notices. This license does not relicense PixelOS, kernel sources, model weights, firmware, Google packages or vendor files. Before distributing a build, review each upstream license and required notices, including model conversions, kernel sources, vendor blobs, firmware and Google packages. A revision pin or working download does not grant redistribution rights. Keep signing secrets and private enrollment data out of source and build artifacts.
