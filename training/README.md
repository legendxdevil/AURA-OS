# Offline model development

The [SmolLM2 LoRA run](https://github.com/legendxdevil/AURA-OS/actions/runs/51724388189) trained an intent classifier. The [INT4 calibration run](https://github.com/legendxdevil/AURA-OS/actions/runs/51730886648) evaluated a score adjustment fitted on 284 training prompts. The debug app displays a suggestion only. See [model measurements and reproduction](../docs/MODELS.md) for evaluation splits, vocabulary gaps and failure cases.

## Separate synthetic dataset and FunctionGemma experiment

Use python3 -B training/check.py for schema, duplicate and synthetic masking checks. Export the 60 training and 20 validation examples with python3 -B training/dataset.py out/data. These are authored text fixtures. Related phrasings can overlap. Use independent speakers and held-out requests before reporting accuracy.

The experimental LoRA entry point expects a local licensed google/functiongemma-270m-it snapshot, PyTorch, Transformers with FunctionGemma support, PEFT and Accelerate. Run python3 -B training/finetune.py LOCAL_MODEL out/adapter on a training host. No model download is attempted. Keep all weights outside Git. The actual tokenizer, optimizer, fine-tuning, conversion and on-device inference have not been validated. An adapter is not an Android runtime model.

The training smoke workflow initializes a tiny random Gemma 3 text model with a synthetic tokenizer. It checks that adapter weights change and stay finite. Temporary weights are deleted. It never downloads pretrained weights and does not validate a production tokenizer or intent accuracy.

## Local intent model and generated-call evaluation

Run `python3 -B training/intent_model.py` to reproduce the integer weights and check Android source drift. The 99 training rows include manually added examples. The 20 held-out cases include four negative prompts. A correct clarification counts as correct. A refusal on a supported command counts as an abstention. The model suggests a shortcut for the user to review.

The LoRA trainer writes `validation.json` with exact generated token matches, clarification counts, wrong actions, malformed calls and a confusion matrix. The smoke job uses random weights and verifies the scorer with known sequences. It does not qualify an adapter for release. Review the [FunctionGemma terms](https://huggingface.co/google/functiongemma-270m-it) before using a local checkpoint. Keep adapter outputs private.

## Speaker evaluation on a private host

This is a CPU experiment for [SpeechBrain ECAPA](https://huggingface.co/speechbrain/spkrec-ecapa-voxceleb). It is separate from Android dictation. Use a trusted, reviewed local snapshot, including its YAML and checkpoints, in an isolated offline environment with Python 3.11, SpeechBrain, CPU PyTorch and matching torchaudio. Never use arbitrary third-party YAML or checkpoints.

Run `python3 -B training/speaker.py /private/ecapa /private/samples` outside CI. Both input directories must be outside this checkout. Supply at least three independent, consented mono PCM16 WAV recordings per group at 16 kHz, 1–10 seconds each. Keep all voice data local. Use different sessions, speaking distances, room noise and languages. No real recordings are included.

| Directory under samples | Purpose |
|---|---|
| enroll | Owner enrollment samples |
| owner_cal | New owner samples for threshold selection |
| other_cal | Consenting speakers for threshold selection |
| owner_test | Independent owner trials |
| other_test | New consenting speakers absent from calibration |
| replay_test | Fresh microphone captures of played-back recordings |

The benchmark normalizes speaker vectors and compares them to the enrollment centroid. It rejects exact duplicate PCM and stops calibration when the score ranges overlap. The threshold is the midpoint of the gap on calibration data only. Held-out rates are reported separately. A small test set cannot establish security. Replayed speech can match a speaker template. Do not use these scores to unlock the device, reveal private data or authorize actions.

Run `python3 -B training/speaker_test.py` for numeric checks without microphone access or dependencies.

## Compare base, tuned and reloaded calls

On the private training host with a licensed local FunctionGemma snapshot, use the CPU versions in the training workflow and run the following from the repository root. Use a fresh output directory. Keep the snapshot and adapter local.

```sh
export HF_HUB_OFFLINE=1 TRANSFORMERS_OFFLINE=1
python3 -B training/finetune.py /private/functiongemma out/adapter
python3 -B training/verify_adapter.py /private/functiongemma out/adapter
```

The first step evaluates the base checkpoint before applying LoRA, then writes baseline.json and validation.json. The second loads the saved tokenizer and adapter from disk on CPU and checks the score counts and confusion matrix for the same 20 held-out prompts. comparison.json reports changes in correct calls and wrong actions. The verifier never approves deployment. Different CPU/GPU inference can change results. Investigate differences before conversion. No weights are packaged into Android.
