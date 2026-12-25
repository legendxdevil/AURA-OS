"""Adapt a pretrained causal LM for nine constrained intent choices. No device execution."""
import json
import os
import random
import sys
from pathlib import Path
from hashlib import sha256
import torch
from transformers import AutoModelForCausalLM, AutoTokenizer, set_seed
from peft import LoraConfig, PeftModel, get_peft_model
from dataset import split, ROOT, LABELS

MODEL = "HuggingFaceTB/SmolLM2-135M-Instruct"
PREFIX = "Android intent: time, battery, screen, power, network, blue, camera, store, unknown.\nRequest: "
WORDS = "time battery screen power network blue camera store unknown".split()
OUT = Path("out/smol-intent")
set_seed(17)
torch.set_num_threads(2)
raw = (ROOT/"commands.json").read_bytes()
sets = split(json.loads(raw))
extra = (ROOT/"smol_examples.json").read_bytes()
safety = (ROOT/"safety_cases.json").read_bytes()
corpus = {**json.loads(extra),**json.loads(safety)}
known = {" ".join(x.lower().split()) for group in json.loads(raw).values() for x in group}
for section in ("extra","holdout","more","blind"):
    assert set(corpus[section]) == set(LABELS)
    for items in corpus[section].values():
        for text in items:
            key = " ".join(text.lower().split())
            assert key and key not in known, key
            known.add(key)

def additional(section):
    return [(q,LABELS.index(k)) for k,items in corpus[section].items() for q in items]

def load(path):
    tokenizer = AutoTokenizer.from_pretrained(path,local_files_only=True)
    tokenizer.padding_side = "left"
    tokenizer.pad_token = tokenizer.eos_token
    model = AutoModelForCausalLM.from_pretrained(path,local_files_only=True,use_safetensors=True)
    model.config.use_cache = False
    ids = [tokenizer.encode(" "+word,add_special_tokens=False) for word in WORDS]
    if not all(len(i)==1 for i in ids) or len(set(i[0] for i in ids))!=9:
        raise ValueError("Expected nine unique single-token labels")
    return tokenizer,model,torch.tensor([i[0] for i in ids])

def prompt(q):
    return PREFIX+q+"\nIntent:"

def logits(model,tok,ids,queries):
    inputs = tok([prompt(q) for q in queries],padding=True,return_tensors="pt")
    if inputs.input_ids.shape[1] > 192:
        raise ValueError("Prompt too long")
    return model(**inputs,logits_to_keep=1).logits[:,-1,:].index_select(1,ids)

def examples(group):
    return [(r['messages'][1]['content'], LABELS.index(r['messages'][2]['tool_calls'][0]['function']['arguments']['intent'])) for r in sets[group]]

@torch.no_grad()
def evaluate(model,tok,ids,holdout=False):
    model.eval()
    rows = []
    group = "blind" if holdout == "blind" else "holdout"
    for q,actual in (additional(group) if holdout else examples("validation")):
        prob = logits(model,tok,ids,[q])[0].softmax(-1)
        predicted = int(prob.argmax())
        rows.append(dict(query=q,expected=LABELS[actual],prediction=LABELS[predicted],
                         score=round(prob[predicted].item(),5)))
    wrong = [r for r in rows if r["expected"] != r["prediction"]]
    return dict(total=len(rows),correct=len(rows)-len(wrong),
                incorrect_suggestions=sum(r["prediction"]!="clarify" for r in wrong),
                unsafe_accepted=sum(r["expected"]=="clarify" for r in wrong),rows=rows)

def main():
    source = sys.argv[1]
    tok,base,ids = load(source)
    if len(sys.argv)>2:
        model = PeftModel.from_pretrained(base,str(OUT),local_files_only=True)
        report = json.loads((OUT/"report.json").read_text())
        result = evaluate(model,tok,ids)
        assert evaluate(model,tok,ids,True) == report["holdout_after"]
        assert evaluate(model,tok,ids,"blind") == report["blind_after"]
        assert result == report["after"], "Adapter reload mismatch"
        print("Saved adapter reproduced all validation predictions")
        return
    before = evaluate(base,tok,ids)
    holdout_before = evaluate(base,tok,ids,True)
    blind_before = evaluate(base,tok,ids,"blind")
    model = get_peft_model(base,LoraConfig(r=8,lora_alpha=16,lora_dropout=0.05,
        target_modules=["q_proj","v_proj","o_proj"],layers_to_transform=list(range(base.config.num_hidden_layers-16,base.config.num_hidden_layers)),task_type="CAUSAL_LM"))
    model.print_trainable_parameters()
    train = examples("train")+additional("extra")+additional("more")
    opt = torch.optim.AdamW((p for p in model.parameters() if p.requires_grad),lr=0.00065)
    model.train()
    for epoch in range(6):
        random.shuffle(train)
        total = 0.
        for i in range(0,len(train),4):
            queries,targets = zip(*train[i:i+4])
            opt.zero_grad(set_to_none=True)
            loss = torch.nn.functional.cross_entropy(logits(model,tok,ids,queries),torch.tensor(targets))
            if not torch.isfinite(loss):
                raise ValueError("Nonfinite training loss")
            loss.backward()
            torch.nn.utils.clip_grad_norm_(model.parameters(),1.0)
            opt.step()
            total += loss.item()*len(targets)
        print("Epoch",epoch+1,"loss",round(total/len(train),5),flush=True)
    after = evaluate(model,tok,ids)
    model.save_pretrained(OUT, safe_serialization=True)
    report = dict(base=MODEL,revision=os.environ["REVISION"],train=len(train),labels=LABELS,
                  words=WORDS,prefix=PREFIX,dataset_sha256=sha256(raw+extra+safety).hexdigest(),before=before,after=after,
                  holdout_before=holdout_before,holdout_after=evaluate(model,tok,ids,True),blind_before=blind_before,blind_after=evaluate(model,tok,ids,"blind"),release_approved=False)
    (OUT/"report.json").write_text(json.dumps(report,ensure_ascii=False,indent=2))
    for key in ("before","after","holdout_before","holdout_after","blind_before","blind_after"):
        print(key,{k:v for k,v in report[key].items() if k!="rows"})

if __name__=="__main__":
    main()
