import sys, tempfile
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from preflight import inventory
with tempfile.TemporaryDirectory() as tmp:
    root=Path(tmp)
    assert not any(inventory(root,'sweet')['sha256'].values())
    path=root/'device/xiaomi/sweet/BoardConfig.mk'
    path.parent.mkdir(parents=True)
    path.write_text('TARGET_KERNEL_CONFIG := sweet_defconfig # fixture')
    make=root/'kernel/xiaomi/sm6150/Makefile'
    make.parent.mkdir(parents=True)
    make.write_text('VERSION = 4\nPATCHLEVEL = 14\nSUBLEVEL = 357\n')
    data=inventory(root,'sweet')
    assert data['config']=='sweet_defconfig'
    assert data['kernel']['SUBLEVEL']=='357'
    assert data['release_approved'] is False
    assert len(data['sha256'])==5
print('Source inventory fixtures passed')
