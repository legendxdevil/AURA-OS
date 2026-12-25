# AURA 0.11-dev · model experiments

## Intent adaptation

The [first experiment](https://github.com/legendxdevil/AURA-OS/actions/runs/51718757623) trained 153,600 LoRA parameters on 60 prompts. It stayed at 7 correct out of 20. The [second experiment](https://github.com/legendxdevil/AURA-OS/actions/runs/51719155409) used 180 authored training prompts, six epochs, 393,216 trainable parameters and the same public [SmolLM2 135M Instruct checkpoint](https://huggingface.co/HuggingFaceTB/SmolLM2-135M-Instruct/tree/12fd25f77366fa6b3b4b768ec3050bf629380bac). These are nine-way next-token choices, not free-form chat or function generation.

| Evaluation | Base correct | Tuned correct | Tuned wrong suggestions | Clarification requests misclassified |
|---|---:|---:|---:|---:|
| Original validation | 7/20 | 16/20 | 4 | 2/4 |
| Additional authored holdout | 5/24 | 18/24 | 6 | 5/8 |

The saved adapter reproduced the predictions when loaded in another process. The sets are small, reuse the same vocabulary and contain no private user data. Treat these scores as development measurements. The adapter can misinterpret negation and unsupported commands. It is excluded from device execution. The existing integer classifier still supplies optional suggestions. The separate FunctionGemma experiment needs an authorized checkpoint.

Run the Pretrained intent experiment workflow manually to regenerate the adapter and report.json. It downloads the pinned public base before training offline. The model weights stay off the phone. For local verification extract the artifact into out/smol-intent, use the same pinned base in local-models/smol and run `python training/smol_intent.py local-models/smol verify` with the workflow dependencies.

## Private wake verification

The [Android run](https://github.com/legendxdevil/AURA-OS/actions/runs/51721096496) checked the APK, unit tests, emulator and product staging. The [CPU checkpoint test](https://github.com/legendxdevil/AURA-OS/actions/runs/51719845556) verified three input lengths. The emulator ran the packaged ECAPA model on a zero tensor without microphone access. These checks establish model compatibility only.

On the separate test handset, use Wake phrase → Check model. Set a secure device credential first. Enroll three times using the same 1–2 second phrase in a quiet room. Previous phrase-only profiles require fresh enrollment. The encrypted local profile contains three templates and normalized 192-dimensional vectors. Audio capture stays in memory. The initial thresholds are experimental. The phrase matcher must pass, at least two speaker similarities must reach 0.60 and all three must reach 0.45.

Use Owner for fresh owner attempts, Other for consenting other speakers and Replay for authorized playback of the enrollment phrase. Record trial counts before leaving the page. The page clears counters on pause. Vary room, noise, distance and speaker. Count rejected owner trials, accepted outsider trials and accepted replays separately. Report unusable trials separately from usable denominators. Do not upload clips, profiles or identifiers.

The filter applies only to the user-started one-minute wake session. It cannot establish exclusive identity or detect every replay. It leaves normal dictation and touch controls available. Matches can only post a notification. Voice unlock, automatic execution and always-on monitoring remain disabled.
