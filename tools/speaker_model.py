"""Retrieve the Apache-2.0 ECAPA conversion for an offline Android build."""
import hashlib
import sys
import shutil
from pathlib import Path
import subprocess

NAME = "kenrunio/transcriber-speaker-onnx"
FILE = "ecapa-any-length.onnx"

def get(url):
    return subprocess.check_output(["curl","-fsSL","--retry","3","--proto","=https",url])

def main():
    revision = "4467ef1f92829ca0ff4bbdaa70d31f7d7d25c12c"
    sha = "700b63064ee98981186f59f247d28e56f7f6ab265d8b50ebb450db5a8ce21dc7"
    print("Revision",revision,"SHA",sha,flush=True)
    raw = get("https://huggingface.co/"+NAME+"/resolve/"+revision+"/"+FILE)
    if hashlib.sha256(raw).hexdigest()!=sha:
        raise ValueError("Unexpected speaker model bytes")
    path = Path("local-models/speaker.onnx")
    path.parent.mkdir(exist_ok=True)
    path.write_bytes(raw)
    if "--android" in sys.argv:
        root = Path("android/app/src/main/assets")
        root.mkdir(exist_ok=True,parents=True)
        license_file = Path("/usr/share/common-licenses/Apache-2.0")
        license_data = license_file.read_bytes() if license_file.exists() else get("https://www.apache.org/licenses/LICENSE-2.0.txt")
        (root/"ECAPA-LICENSE.txt").write_bytes(license_data)
        shutil.copyfile(path,root/"speaker.onnx")

if __name__ == "__main__":
    main()
