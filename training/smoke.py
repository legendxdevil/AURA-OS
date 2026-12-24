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
    weights = load_file(out/"adapter_model.safetensors")
    assert all(torch.isfinite(w).all() for w in weights.values())
    assert any("lora_B" in k and w.abs().sum().item() > 0 for k,w in weights.items())
    assert json.loads((out/"adapter_config.json").read_text())["peft_type"]=="LORA"
    print("Temporary LoRA adapter updated, saved and verified")
