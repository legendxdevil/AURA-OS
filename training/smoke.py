"""Exercise the complete training loop with tiny random weights, no model downloads."""
import json
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
import torch
from tokenizers import Tokenizer
from tokenizers.models import WordLevel
from tokenizers.pre_tokenizers import WhitespaceSplit
from transformers import Gemma3ForCausalLM, Gemma3TextConfig, PreTrainedTokenizerFast
from safetensors.torch import load_file

torch.manual_seed(7)
with TemporaryDirectory() as tmp:
    base = Path(tmp) / "random"
    out = Path(tmp) / "trained"
    vocab = {token:i for i,token in enumerate(
        "PAD UNK BOS EOS QUERY ANSWER time battery display saver wifi bluetooth camera store clarify".split())}
    backend = Tokenizer(WordLevel(vocab=vocab,unk_token="UNK"))
    backend.pre_tokenizer = WhitespaceSplit()
    tokenizer = PreTrainedTokenizerFast(tokenizer_object=backend,pad_token="PAD",unk_token="UNK",
        bos_token="BOS",eos_token="EOS")
    tokenizer.chat_template = """BOS QUERY {{ messages[1]['content'] }} ANSWER {% if not add_generation_prompt %}{{ messages[2]['tool_calls'][0]['function']['arguments']['intent'] }} EOS{% endif %}"""
    tokenizer.save_pretrained(base)
    config = Gemma3TextConfig(vocab_size=len(vocab), hidden_size=32, intermediate_size=64,
        num_hidden_layers=2, num_attention_heads=2, num_key_value_heads=1, head_dim=16,
        max_position_embeddings=128, sliding_window=64, pad_token_id=0, bos_token_id=2, eos_token_id=3)
    Gemma3ForCausalLM(config).save_pretrained(base)
    subprocess.run([sys.executable, str(Path(__file__).with_name("finetune.py")), str(base), str(out)],check=True)
    subprocess.run([sys.executable,str(Path(__file__).with_name("verify_adapter.py")),str(base),str(out)],check=True)
    comparison = json.loads((out/"comparison.json").read_text())
    assert comparison["before"]["total"] == comparison["after"]["total"] == 20
    assert comparison["reloaded"] and comparison["release_approved"] is False
    weights = load_file(out/"adapter_model.safetensors")
    assert all(torch.isfinite(w).all() for w in weights.values())
    assert any("lora_B" in k and w.abs().sum().item() > 0 for k,w in weights.items())
    assert json.loads((out/"adapter_config.json").read_text())["peft_type"]=="LORA"
    print("Temporary LoRA adapter updated, saved and verified")

    report = json.loads((out/"validation.json").read_text())
    counts = report["counts"]
    assert counts["total"] == 20 == sum(sum(c.values()) for c in report["confusion"].values())
    assert sum(counts.values()) == 2*counts["total"]
    print("Exact tool generation scored for all 20 held-out prompts")

    # Fixed token sequences exercise all error buckets independently of model quality.
    from dataset import split, ROOT
    from finetune import encode
    from evaluate_calls import evaluate_calls
    from types import SimpleNamespace
    class Stub(torch.nn.Module):
        device = "cpu"
        generation_config = SimpleNamespace(eos_token_id=vocab["EOS"])
        outputs = iter(["time","clarify","store","UNK"])
        def generate(self,input_ids,**kwargs):
            return torch.cat((input_ids,torch.tensor([[vocab[next(self.outputs)],vocab["EOS"]]])),dim=1)
    validation = split(json.loads((ROOT/"commands.json").read_text()))["validation"]
    result = evaluate_calls(Stub(),tokenizer,validation[:4],encode)
    assert result["counts"] == dict(total=4,correct=1,abstained=1,wrong_action=1,malformed=1)
    print("Exact call, clarification, wrong action and malformed generation checks passed")
