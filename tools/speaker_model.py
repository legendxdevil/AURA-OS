"""Retrieve the Apache-2.0 ECAPA conversion for an offline Android build."""
import hashlib
import json
from pathlib import Path
import subprocess

NAME = "kenrunio/transcriber-speaker-onnx"
FILE = "ecapa-any-length.onnx"

def get(url):
    return subprocess.check_output(["curl","-fsSL","--retry","3","--proto","=https",url])

def main():
    info = json.loads(get("https://huggingface.co/api/models/"+NAME+"?blobs=true"))
    assert info["cardData"]["license"] == "apache-2.0" and not info["gated"]
    revision = info["sha"]
    sha = next(f["lfs"]["sha256"] for f in info["siblings"] if f["rfilename"]==FILE)
    print("Revision",revision,"SHA",sha,flush=True)
    raw = get("https://huggingface.co/"+NAME+"/resolve/"+revision+"/"+FILE)
    assert hashlib.sha256(raw).hexdigest()==sha
    path = Path("local-models/speaker.onnx")
    path.parent.mkdir(exist_ok=True)
    path.write_bytes(raw)

if __name__ == "__main__":
    main()
