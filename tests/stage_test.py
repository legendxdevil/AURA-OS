import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from stage_rom import ET,manifest,product

nodes=ET.fromstring(manifest()).findall('project')
assert len(nodes)==8
assert len({n.get('path') for n in nodes})==8
try:
    product(b'PRODUCT_NAME := custom_sweet')
except ValueError:
    pass
else:
    raise AssertionError('Unexpected input accepted')
print('Manifest and source rejection checks passed')
