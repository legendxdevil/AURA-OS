# AURA 0.13-dev

The [calibration experiment](https://github.com/legendxdevil/AURA-OS/actions/runs/51730886648) fitted a nine-score adjustment on the original 284 training prompts. The INT4 model remains confined to debug builds. Only one native model may hold an inference lease at once. The current policy pauses new model sessions when Android reports low memory or less than 320 MiB above its low-memory threshold. It uses one worker below 768 MiB of headroom and two otherwise. Idle wake capture polls less often. These thresholds are engineering choices pending Redmi measurements.

| CPU evaluation | Original INT4 | Smaller quantization blocks | Calibrated original |
|---|---:|---:|---:|
| Validation | 15/20 | 14/20 | 17/20 |
| Holdout | 17/24 | 20/24 | 17/24 |
| Previously new prompts | 34/40 | 34/40 | 35/40 |
| Mobile comparison | 35/40 | 34/40 | 36/40 |

The calibrated model is 95,526,931 bytes and scored 105/124 across these development sets. It incorrectly suggested actions for three clarification requests on the mobile comparison, up from two. No claim of production safety or phone accuracy follows. Only 62/124 prompts used words available in the debug lexicon before additional policy checks. The [alternative export](https://github.com/legendxdevil/AURA-OS/actions/runs/51730530749) is larger and scored lower overall. GitHub Actions now checks calibrated artifact 17827725670. Reproduction requires the adapter, original INT4 artifact and the pinned base. Update expired run IDs, review scores and re-pin digests together.

## Historical AURA 0.12-dev · offline intent and voice experiments

## Mobile inference

The [third training run](https://github.com/legendxdevil/AURA-OS/actions/runs/51724388189) adapts the same SmolLM2 base with 284 authored training requests. It adds 104 training examples and a disjoint set of 40 new prompts. The first two evaluation sets informed development. The [mobile export](https://github.com/legendxdevil/AURA-OS/actions/runs/51725519563) merges LoRA weights and converts 211 matrix operations to INT4, with INT8 embeddings. The model is 95,526,452 bytes. It ranks nine labels. No text generation is included.

| Set | Tuned correct | Quantized correct | Quantized false accepts on clarify requests | Within Android word list |
|---|---:|---:|---:|---:|
| Validation | 19/20 | 15/20 | 0/4 | 13/20 |
| Additional holdout | 20/24 | 17/24 | 2/8 | 7/24 |
| New prompts | 34/40 | 34/40 | 4/16 | 15/40 |

These are CPU results using full tokenization. They do not measure accuracy on Android. The debug lab only knows words from training and rejects additional inputs before inference. Its optional labels require a 0.90 score within the nine choices and agreement with the local classifier or an exact canonical command. Scores are not calibrated probabilities. Try **Intent lab** → **Run INT4** to check the offline example and see elapsed times. The [API 35 emulator](https://github.com/legendxdevil/AURA-OS/actions/runs/51727255701) reproduced the host's top label for the default probe. This screen cannot initiate a device action. The release app does not bundle this intent model.

The mobile workflow downloads the adapter from run 51724388189. The original Android workflow checked SHA-256 of the model and token map from artifact 17825570496 before including it in debug assets. The experiments have 30-day artifact retention. After expiration, regenerate the training artifact, update the mobile workflow run ID, rerun export and review the new checksums and metrics before refreshing the Android pins. The lab is optional. For a local debug build, place reviewed intent.onnx, tokens.json, LICENSE and NOTICE under android/app/src/debug/assets/intent before assembly. Do not import arbitrary models.

## Duplicate voice checks

The wake service compares short acoustic sign patterns against enrolled samples and up to four recent accepted samples. It rejects near-identical patterns with up to two frames of displacement. Recent patterns are process-local, expire for matching after ten minutes and clear on profile deletion. Private trials use a separate window cleared when leaving the screen. Enrollment now asks for a fresh take if a sample repeats. Speaker inference is limited to five attempts per minute-long session and spaced at least three seconds apart. These heuristics need real-device testing. A recording played through a speaker may sound different enough to evade this filter. Voice is never an unlock credential.

## AURA 0.11-dev · model experiments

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
