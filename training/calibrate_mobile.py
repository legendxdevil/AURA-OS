"""CPU export of a merged AURA intent adapter. No text generation or Android actions."""
import gc
import json
import logging
import time
from pathlib import Path
from hashlib import sha256
import numpy as np
import torch
from torch import nn
import onnx
import onnxruntime as ort
from peft import PeftModel
from smol_intent import OUT, LABELS, load, prompt, logits, examples, additional, PREFIX
from onnxruntime.quantization import quant_utils
try:
    from onnxruntime.quantization import matmul_nbits_quantizer as quant
except ImportError:
    from onnxruntime.quantization import matmul_4bits_quantizer as quant

SIZE = 96
DEST = Path("out/mobile")
DEST.mkdir(parents=True,exist_ok=True)
FP = Path("out/float.onnx")
INT = DEST/"intent.onnx"

def summarize(rows):
    return dict(total=len(rows),correct=sum(p==e for p,e in rows),
                wrong_suggestions=sum(p!=e and p!=8 for p,e in rows),
                false_accepts=sum(p!=8 and e==8 for p,e in rows))

@torch.no_grad()
def run():
    tok,base,ids = load("local-models/smol")
    model = base
    report = json.loads((OUT/"report.json").read_text())
    print("Base",report["revision"],"adapter",sha256((OUT/"adapter_model.safetensors").read_bytes()).hexdigest())
    # Learn a small residual on the nine output scores. Only training requests enter the fit.
    def encode(q):
        seq = tok.encode(prompt(q))
        assert len(seq)<=SIZE, (q,len(seq))
        return torch.tensor([seq+[0]*(SIZE-len(seq))]),len(seq)-1
    del model,base
    gc.collect()
    opts = ort.SessionOptions()
    opts.intra_op_num_threads=2
    old_path="out/reference/intent.onnx"
    ref=ort.InferenceSession(old_path,sess_options=opts,providers=["CPUExecutionProvider"])
    train=examples("train")+additional("extra")+additional("more")
    features=[]
    for q,_ in train:
        x,pos=encode(q)
        features.append(ref.run(None,{"ids":x.numpy()})[0][0,pos].copy())
    X=torch.tensor(np.stack(features))
    Y=torch.tensor([y for _,y in train])
    X=X-X.mean(dim=1,keepdim=True)
    assert len(Y)==284 and torch.isfinite(X).all()
    with torch.enable_grad():
        W=nn.Parameter(torch.eye(9))
        bias=nn.Parameter(torch.zeros(9))
        opt=torch.optim.Adam([W,bias],lr=.015)
        for _ in range(250):
            opt.zero_grad()
            pred=X@W+bias
            loss=nn.functional.cross_entropy(pred,Y)+.03*(W-torch.eye(9)).square().sum()+.01*bias.square().sum()
            loss.backward()
            opt.step()
    mat=((torch.eye(9)-torch.ones(9,9)/9)@W.detach()).numpy()
    adjust=bias.detach().numpy().copy()
    # Clarification is preferable to a mistaken shortcut in the preview.
    adjust[8]+=1.0
    g=onnx.load(old_path)
    final=g.graph.output[0].name
    source=next(n for n in g.graph.node if final in n.output)
    source.output[list(source.output).index(final)]="raw_intents"
    for tag,values in [("alignment",mat),("offset",adjust)]:
        g.graph.initializer.append(onnx.numpy_helper.from_array(values,tag))
    g.graph.node.extend([onnx.helper.make_node("MatMul",["raw_intents","alignment"],["aligned"]),
                         onnx.helper.make_node("Add",["aligned","offset"],[final])])
    count=sum(n.op_type=="MatMulNBits" for n in g.graph.node)
    onnx.checker.check_model(g)
    onnx.save(g,str(INT))
    print("INT4 nodes",count,"export bytes",INT.stat().st_size)
    del g,ref
    gc.collect()
    opts = ort.SessionOptions()
    opts.intra_op_num_threads=2
    session = ort.InferenceSession(str(INT),sess_options=opts,providers=["CPUExecutionProvider"])
    # A bounded word lexicon uses training text only. No label or test lookup on device.
    words = sorted({word for q,_ in examples("train")+additional("extra")+additional("more") for word in q.split()})
    prefix = tok.encode(PREFIX.rstrip())
    suffix = tok.encode("\nIntent:",add_special_tokens=False)
    pieces = {w:tok.encode(" "+w,add_special_tokens=False) for w in words}
    def parts(q):
        if any(w not in pieces for w in q.split()): return None
        return prefix+sum((pieces[w] for w in q.split()),[])+suffix
    for q,_ in examples("train")+additional("extra")+additional("more"):
        assert parts(q)==tok.encode(prompt(q)),q
    metadata = dict(prefix=prefix,suffix=suffix,words=pieces,labels=LABELS,size=SIZE)
    backend=json.loads(tok.backend_tokenizer.to_str())
    print("Tokenizer",backend["pre_tokenizer"],backend["normalizer"],backend["model"]["type"])
    fresh = json.loads(Path("training/mobile_cases.json").read_text())
    new = [(q,LABELS.index(k)) for k,group in fresh.items() for q in group]
    prior = examples("train")+additional("more")+additional("extra")+examples("validation")+additional("holdout")+additional("blind")
    keys = [" ".join(q.casefold().split()) for q,_ in prior+new]
    assert len(set(keys))==len(keys) and len(new)==40
    reference = ort.InferenceSession("out/reference/intent.onnx",sess_options=opts,providers=["CPUExecutionProvider"])
    old = []
    for q,y in new:
        x,pos=encode(q)
        old.append((int(reference.run(None,{"ids":x.numpy()})[0][0,pos].argmax()),y))
    print("Original fresh",summarize(old))
    results = {"reference_fresh":summarize(old)}
    for group,rows in [("validation",examples("validation")),("holdout",additional("holdout")),("blind",additional("blind")),("fresh",new)]:
        full,limited = [],[]
        for q,expected in rows:
            x,pos = encode(q)
            scores, = session.run(None,{"ids":x.numpy()})
            assert np.isfinite(scores).all()
            predicted = int(scores[0,pos].argmax())
            full.append((predicted,expected))
            if parts(q) is not None:
                assert parts(q)==tok.encode(prompt(q))
                limited.append((predicted,expected))
        results[group]=dict(full=summarize(full),known_words=summarize(limited))
        print(group,results[group])
    x,pos=encode("time batao")
    metadata["probe"] = int(session.run(None,{"ids":x.numpy()})[0][0,pos].argmax())
    (DEST/"tokens.json").write_text(json.dumps(metadata,ensure_ascii=False))
    (DEST/"metrics.json").write_text(json.dumps(dict(results=results,nodes=count,bytes=INT.stat().st_size,
        revision=report["revision"],approved=False),indent=2))
    for file in sorted(DEST.iterdir()): print("Digest",file.name,sha256(file.read_bytes()).hexdigest())

if __name__=="__main__":
    run()
