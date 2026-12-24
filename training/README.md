# Offline training preparation

Use python3 -B training/check.py for schema, duplicate and synthetic masking checks. Export the 60 training and 20 validation examples with python3 -B training/dataset.py out/data. These are authored text fixtures. Related phrasings can overlap. Use independent speakers and held-out requests before reporting accuracy.

The experimental LoRA entry point expects a local licensed google/functiongemma-270m-it snapshot, PyTorch, Transformers with FunctionGemma support, PEFT and Accelerate. Run python3 -B training/finetune.py LOCAL_MODEL out/adapter on a training host. No model download is attempted. Keep all weights outside Git. The actual tokenizer, optimizer, fine-tuning, conversion and on-device inference have not been validated. An adapter is not an Android runtime model.

The training smoke workflow initializes a tiny random Gemma 3 text model with a synthetic tokenizer. It checks that adapter weights change and stay finite. Temporary weights are deleted. It never downloads pretrained weights and does not validate a production tokenizer or intent accuracy.
