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

class IntentGraph(nn.Module):
    """Right padding cannot influence earlier positions under causal attention."""
    def __init__(self,model,labels):
        super().__init__()
        body = model.model
        cfg = model.config
        self.h = cfg.num_attention_heads
        self.k = cfg.num_key_value_heads
        self.d = cfg.hidden_size//self.h
        assert self.h%self.k == 0 and not cfg.attention_bias
        self.layers = body.layers
        self.norm = body.norm
        self.register_buffer("head",model.lm_head.weight[labels].T.contiguous())
        emb = body.embed_tokens.weight
        scale = emb.abs().amax(1,keepdim=True).clamp_min(1e-8)/127
        self.register_buffer("lookup",torch.round(emb/scale).clamp(-127,127).to(torch.int8))
        self.register_buffer("scale",scale)
        cos,sin = body.rotary_emb(emb,torch.arange(SIZE)[None])
        self.register_buffer("cos",cos.unsqueeze(1))
        self.register_buffer("sin",sin.unsqueeze(1))
        self.register_buffer("mask",torch.triu(torch.full((SIZE,SIZE),-1e4),1))

    def rotate(self,t):
        a,b = t.chunk(2,dim=-1)
        return t*self.cos+torch.cat((-b,a),dim=-1)*self.sin

    def forward(self,ids):
        x = self.lookup[ids].float()*self.scale[ids]
        for layer in self.layers:
            att = layer.self_attn
            y = layer.input_layernorm(x)
            q = self.rotate(att.q_proj(y).view(1,SIZE,self.h,self.d).transpose(1,2))
            k = self.rotate(att.k_proj(y).view(1,SIZE,self.k,self.d).transpose(1,2))
            v = att.v_proj(y).view(1,SIZE,self.k,self.d).transpose(1,2)
            k = k.repeat_interleave(self.h//self.k,1)
            v = v.repeat_interleave(self.h//self.k,1)
            a = torch.softmax(q @ k.transpose(-1,-2)*(self.d**-.5)+self.mask,dim=-1)
            x = x + att.o_proj((a @ v).transpose(1,2).reshape(1,SIZE,-1))
            x = x + layer.mlp(layer.post_attention_layernorm(x))
        return self.norm(x) @ self.head

def summarize(rows):
    return dict(total=len(rows),correct=sum(p==e for p,e in rows),
                wrong_suggestions=sum(p!=e and p!=8 for p,e in rows),
                false_accepts=sum(p!=8 and e==8 for p,e in rows))

@torch.no_grad()
def run():
    tok,base,ids = load("local-models/smol")
    model = PeftModel.from_pretrained(base,str(OUT),local_files_only=True).merge_and_unload().eval()
    report = json.loads((OUT/"report.json").read_text())
    print("Base",report["revision"],"adapter",sha256((OUT/"adapter_model.safetensors").read_bytes()).hexdigest())
    graph = IntentGraph(model,ids).eval()
    def encode(q):
        seq = tok.encode(prompt(q))
        assert len(seq)<=SIZE, (q,len(seq))
        return torch.tensor([seq+[0]*(SIZE-len(seq))]),len(seq)-1
    # Verify architecture independently of quantization before export.
    original = graph.lookup
    scales = graph.scale
    graph.lookup = model.model.embed_tokens.weight.detach()
    graph.scale = torch.ones_like(scales)
    for q in ("time batao","battery kitni hai","कैमरा खोलो"):
        x,pos = encode(q)
        torch.testing.assert_close(graph(x)[0,pos],logits(model,tok,ids,[q])[0],atol=.002,rtol=.002)
    graph.lookup = original
    graph.scale = scales
    print("Float graph matches merged PyTorch logits")
    torch.onnx.export(graph,(x,),str(FP),input_names=["ids"],output_names=["scores"],
                      opset_version=18,dynamo=False,do_constant_folding=True)
    del model,base,graph
    gc.collect()
    logging.disable(logging.INFO)
    config = quant.DefaultWeightOnlyQuantConfig(block_size=16,is_symmetric=True,
        accuracy_level=1,quant_format=quant_utils.QuantFormat.QOperator,op_types_to_quantize=("MatMul",))
    cls = getattr(quant,"MatMulNBitsQuantizer",None) or quant.MatMul4BitsQuantizer
    fp = onnx.load(str(FP))
    head = [n.name for n in fp.graph.node if n.op_type=="MatMul" and n.input[1]=="head"]
    assert len(head)==1,head
    job = cls(fp,nodes_to_exclude=head,algo_config=config)
    job.process()
    count = sum(n.op_type=="MatMulNBits" for n in job.model.model.graph.node)
    assert count>=180,count
    onnx.save(job.model.model,str(INT))
    del job,fp
    gc.collect()
    print("INT4 nodes",count,"export bytes",INT.stat().st_size)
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
