"""Reload the saved adapter in a new process and check exact-call reproducibility."""
import argparse
import hashlib
import json
from pathlib import Path
from dataset import ROOT, split
from evaluate_calls import evaluate_calls
from finetune import encode

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("model",type=Path)
    parser.add_argument("adapter",type=Path)
    args = parser.parse_args()
    if not args.model.is_dir() or not (args.adapter/"adapter_model.safetensors").is_file():
        parser.error("Provide a local base directory and safetensors adapter")
    from transformers import AutoTokenizer, AutoModelForCausalLM
    from peft import PeftModel
    import torch
    from safetensors.torch import load_file
    weights = load_file(args.adapter/"adapter_model.safetensors")
    if not all(torch.isfinite(x).all() for x in weights.values()) or not any(
            "lora_B" in k and x.abs().sum().item()>0 for k,x in weights.items()):
        raise ValueError("Non-finite or unchanged adapter")
    tokenizer = AutoTokenizer.from_pretrained(str(args.adapter), local_files_only=True)
    base = AutoModelForCausalLM.from_pretrained(str(args.model),local_files_only=True,use_safetensors=True)
    model = PeftModel.from_pretrained(base,str(args.adapter),local_files_only=True)
    data = (ROOT/"commands.json").read_bytes()
    validation = split(json.loads(data))["validation"]
    report = evaluate_calls(model,tokenizer,validation,encode)
    expected = json.loads((args.adapter/"validation.json").read_text())
    if report != expected:
        raise ValueError("Reloaded scores or confusion matrix differ. Review runtime and checkpoint.")
    before = json.loads((args.adapter/"baseline.json").read_text())["counts"]
    after = report["counts"]
    result = dict(dataset_sha256=hashlib.sha256(data).hexdigest(),before=before,after=after,
                  correct_delta=after["correct"]-before["correct"],
                  wrong_action_delta=after["wrong_action"]-before["wrong_action"],
                  reloaded=True,release_approved=False)
    (args.adapter/"comparison.json").write_text(json.dumps(result,indent=2)+"\n")
    print(json.dumps(result))

if __name__ == "__main__":
    main()
