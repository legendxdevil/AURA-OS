"""Verify pinned Git objects and generated configuration. This never approves a ROM."""
import json
import subprocess
import sys
from pathlib import Path

spec = json.loads((Path(__file__).resolve().parents[1]/'device/sweet.lock.json').read_text())
root = Path(sys.argv[1]).resolve()

def check(value, expected):
    if value != expected:
        raise SystemExit(f"Expected {expected!r}, got {value!r}")

for source in spec['sources']:
    folder = root/source['path']
    def git(*args):
        return subprocess.check_output(['git','-C',str(folder),*args],text=True).strip()
    check(git('rev-parse','HEAD'),source['commit'])
    for name,blob in source['blobs'].items():
        check(git('hash-object',name),blob)

device = (root/'device/xiaomi/sweet/BoardConfig.mk').read_text()
common = (root/'device/xiaomi/sm6150-common/BoardConfigCommon.mk').read_text()
kernel = root/'kernel/xiaomi/sm6150'
check('TARGET_KERNEL_CONFIG := sweet_defconfig' in device.splitlines(),True)
check('TARGET_KERNEL_SOURCE := kernel/xiaomi/sm6150' in common.splitlines(),True)
config = set(Path(sys.argv[2]).read_text().splitlines())
for key in ('SECURITY_SELINUX','THERMAL','CPU_IDLE','SUSPEND','ZRAM','ARM64'):
    check('CONFIG_'+key+'=y' in config,True)
for key in ('KSU','KSU_SUSFS','SUSFS'):
    check(any(line.startswith('CONFIG_'+key+'=') for line in config),False)
print("Pinned refs, six blobs and kernel config checks passed. Vendor and runtime audits pending.")
