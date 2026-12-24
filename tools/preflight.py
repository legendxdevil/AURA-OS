"""Read-only inventory of a local Android source checkout. No network or device access."""
from pathlib import Path
import argparse, hashlib, json, re, subprocess

def inventory(root, device):
    if not re.fullmatch(r'[a-zA-Z0-9_-]+',device):
        raise ValueError('invalid codename')
    base=root/'device/xiaomi'/device
    kernel=root/'kernel/xiaomi/sm6150'
    paths=[base/'BoardConfig.mk',root/'device/xiaomi/sm6150-common/BoardConfigCommon.mk',
           kernel/'Makefile',root/'vendor/xiaomi'/device/'Android.bp']
    def read(path):
        return path.read_text(errors='replace') if path.is_file() else ''
    def var(path,name):
        match=re.search(r'^\s*'+name+r'\s*:?=\s*([^#\n]+)',read(path),re.M)
        return match[1].strip() if match else None
    config=var(paths[0],'TARGET_KERNEL_CONFIG')
    if config and re.fullmatch('[a-zA-Z0-9_-]+',config):
        paths.append(kernel/'arch/arm64/configs'/config)
    revisions={}
    for path in paths[:4]:
        p=path.parent
        if (p/'.git').exists():
            result=subprocess.run(['git','-C',str(p),'rev-parse','HEAD'],capture_output=True,text=True)
            revisions[str(p.relative_to(root))]=result.stdout.strip() or None
        else:
            revisions[str(p.relative_to(root))]=None
    return dict(target=device,config=config,revisions=revisions,
        kernel={v:var(kernel/'Makefile',v) for v in ['VERSION','PATCHLEVEL','SUBLEVEL','EXTRAVERSION']},
        sha256={str(p.relative_to(root)):hashlib.sha256(p.read_bytes()).hexdigest() if p.is_file() else None for p in paths},
        release_approved=False)
if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('root',type=Path)
    parser.add_argument('--device',default='sweet')
    args=parser.parse_args()
    data=inventory(args.root,args.device)
    print(json.dumps(data,indent=2))
    if not data['config'] or len(data['sha256'])!=5 or not all(data['sha256'].values()) or not all(data['revisions'].values()):
        raise SystemExit(2)
