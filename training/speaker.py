"""Private CPU benchmark for external test-device recordings. No voice unlock."""
import argparse
import hashlib
import json
import math
import os
from pathlib import Path
import tempfile
import wave

GROUPS = ("enroll","owner_cal","other_cal","owner_test","other_test","replay_test")

def unit(vector):
    size = math.hypot(*vector)
    if not math.isfinite(size) or size < 1e-8:
        raise ValueError("Invalid vector")
    return [x / size for x in vector]

def benchmark(groups):
    if set(groups) != set(GROUPS) or any(len(groups[k]) < 3 for k in GROUPS):
        raise ValueError("Need three or more distinct samples per group")
    enroll = [unit(x) for x in groups["enroll"]]
    center = unit([sum(col) for col in zip(*enroll, strict=True)])
    def score(vector):
        return sum(x*y for x,y in zip(unit(vector),center,strict=True))
    scores = {k:[score(x) for x in groups[k]] for k in GROUPS[1:]}
    lo, hi = max(scores["other_cal"]), min(scores["owner_cal"])
    if hi <= lo:
        return {"calibrated":False, "reason":"Overlapping calibration scores"}
    threshold = (lo+hi)/2
    def errors(key, owner=False):
        batch = scores[key]
        count = sum((s >= threshold) != owner for s in batch)
        return dict(errors=count,total=len(batch),rate=count/len(batch))
    return dict(calibrated=True,threshold=threshold,owner_rejected=errors("owner_test",True),
                outsider_accepted=errors("other_test"),replay_accepted=errors("replay_test"))

def read_pcm(path, seen):
    with wave.open(str(path),"rb") as wav:
        n = wav.getnframes()
        if (wav.getnchannels(),wav.getsampwidth(),wav.getframerate()) != (1,2,16000) or not 16000 <= n <= 160000:
            raise ValueError("Expected 1–10 seconds of mono PCM16 WAV at 16 kHz")
        data = wav.readframes(n)
    digest = hashlib.sha256(data).digest()
    if len(data) != n*2 or digest in seen:
        raise ValueError("Truncated or duplicate recording")
    seen.add(digest)
    return data

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("snapshot",type=Path)
    parser.add_argument("samples",type=Path)
    args = parser.parse_args()
    if not (args.snapshot/"hyperparams.yaml").is_file():
        parser.error("Local trusted ECAPA snapshot required")
    for root in (args.samples,args.snapshot):
        if root.resolve().is_relative_to(Path(__file__).resolve().parents[1]):
            parser.error("Keep private inputs outside this repository")
    os.environ["HF_HUB_OFFLINE"]="1"
    import torch
    from speechbrain.inference.speaker import EncoderClassifier
    seen = set()
    with tempfile.TemporaryDirectory() as tmp, torch.inference_mode():
        model = EncoderClassifier.from_hparams(source=str(args.snapshot.resolve()),
            savedir=tmp,overrides={"pretrained_path":str(args.snapshot.resolve())},
            run_opts={"device":"cpu"})
        groups = {}
        for key in GROUPS:
            groups[key] = []
            for path in sorted((args.samples/key).glob("*.wav")):
                data = read_pcm(path,seen)
                samples = torch.frombuffer(bytearray(data),dtype=torch.int16).float()/32768
                if samples.std().item() < 0.001:
                    raise ValueError("Recording too quiet")
                groups[key].append(model.encode_batch(samples.unsqueeze(0)).flatten().tolist())
        print(json.dumps(benchmark(groups),indent=2))

if __name__ == "__main__":
    main()
