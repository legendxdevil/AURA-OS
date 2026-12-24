"""Restore pre-override source files in isolated Git indexes. Never changes the source checkout."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile

PROJECTS = {
    "PixelOS-AOSP/android_packages_apps_Settings": {
        "path": "packages/apps/Settings",
        "remove": [
            "61a59e5e57465b4f1bda0a3149325f7c7ec7a24d",
            "ea10bbfcce6f026cb9d001bb810d058005edd98e"
        ],
        "head": "61a59e5e57465b4f1bda0a3149325f7c7ec7a24d"
    },
    "PixelOS-AOSP/android_frameworks_base": {
        "path": "frameworks/base",
        "remove": [
            "8c017a40138e42542088ddb5bb898072a6e23735",
            "7d1b3158f59220420ffb3da15787dd4c971a9123"
        ],
        "head": "8c017a40138e42542088ddb5bb898072a6e23735"
    },
    "PixelOS-AOSP/android_external_bouncycastle": {
        "path": "external/bouncycastle",
        "remove": [
            "73eb549c17dbc1c7e01170d7e6733996bcf394de"
        ],
        "head": "73eb549c17dbc1c7e01170d7e6733996bcf394de"
    },
    "PixelOS-AOSP/android_system_core": {
        "path": "system/core",
        "remove": [
            "80305f011094c4cabf2e5a2df699b7089fad5bc2"
        ],
        "head": "80305f011094c4cabf2e5a2df699b7089fad5bc2"
    },
    "PixelOS-AOSP/android_vendor_custom": {
        "path": "vendor/custom",
        "remove": [
            "c1247c1dd648620e77a2e41155be961885eb6095"
        ],
        "head": "d4da49c0bf8b3bb76dfd1b9e3357a863d80c1cb5"
    },
    "PixelOS-AOSP/android_device_custom_sepolicy": {
        "path": "device/custom/sepolicy",
        "remove": [
            "02fd02bdd521ff2dd38e6215a3f9ae64fbbc9055"
        ],
        "head": "02fd02bdd521ff2dd38e6215a3f9ae64fbbc9055"
    },
    "PixelOS-AOSP/android_system_sepolicy": {
        "path": "system/sepolicy",
        "remove": [
            "b74a4440f9232ecd8783279f93eed3d554c4249e"
        ],
        "head": "b74a4440f9232ecd8783279f93eed3d554c4249e"
    }
}
# Reject known override packages even if an earlier version would reintroduce them.
MARKERS = re.compile(rb'PlayIntegritySpoofService|TrickyStore(?:Service|Attestation|Targets)|android/security/(?:pif|trickystore)/|com/android/server/spoof/|CertificateHacker|SpoofManager|PixelPropsUtils|PlayIntegrityFix', re.I)
SHA = re.compile(r'^[a-f0-9]{40}$')

def run(repo, *args, env=None, data=None):
    return subprocess.run(['git','-C',str(repo),*args], check=True, input=data,
                          stdout=subprocess.PIPE, env=env).stdout

def restore(name, info, repo, output):
    head = info['head']
    revisions = [head] + info['remove']
    if not all(SHA.fullmatch(ref) for ref in revisions):
        raise ValueError('Invalid pin')
    if repo is None:
        repo = output/'checkout'
        subprocess.run(['git','init','-q',str(repo)],check=True)
        run(repo,'remote','add','origin','https://github.com/'+name+'.git')
        run(repo,'config','remote.origin.promisor','true')
        run(repo,'config','remote.origin.partialclonefilter','blob:none')
        run(repo,'fetch','--quiet','--no-tags','--depth=2','--filter=blob:none','origin',*sorted(set(revisions)))
    elif run(repo,'rev-parse','HEAD').decode().strip()!=head or run(repo,'status','--porcelain'):
        raise ValueError('Expected clean pinned checkout for '+name)
    env=dict(os.environ,GIT_INDEX_FILE=str(output/'isolated-index'))
    def index(*args, data=None):
        return run(repo,*args,env=env,data=data)
    index('read-tree',head)
    touched=set()
    for commit in info['remove']:
        parents=run(repo,'show','-s','--format=%P',commit).decode().split()
        if len(parents)!=1:
            raise ValueError('Expected one parent for '+commit)
        parent=parents[0]
        paths=run(repo,'diff','--no-renames','--name-only','-z',parent,commit).split(b'\0')
        touched.update(p.decode() for p in paths if p)
        delta=run(repo,'diff','--unified=1','--no-ext-diff','--no-textconv','--binary','--no-renames',parent,commit)
        if not delta:
            raise ValueError('Empty change')
        index('apply','--cached','--reverse','--whitespace=nowarn','-',data=delta)
    result=index('write-tree').decode().strip()
    paths=run(repo,'ls-tree','-r','--name-only',result).splitlines()
    residual=[p.decode() for p in paths if MARKERS.search(p)]
    changed=[p.decode() for p in index('diff','--cached','--name-only','-z',head).split(b'\0') if p]
    if not changed or not set(changed).issubset(touched):
        raise ValueError('Unexpected changes for '+name)
    # Only examine paths in this series. Separate full-tree review is required.
    present=sorted(set(touched).intersection(p.decode() for p in paths))
    if present:
        files=run(repo,'ls-tree','-r',result,'--',*present).splitlines()
        ids=[line.split()[2] for line in files if line.startswith(b'100')]
        if ids:
            run(repo,'cat-file','--batch-check',data=b'\n'.join(ids)+b'\n')
        for path in present:
            if MARKERS.search(run(repo,'show',result+':'+path)):
                residual.append(path)
    patch=index('diff','--cached','--no-ext-diff','--no-textconv','--binary',head)
    if name.endswith('/android_system_sepolicy') and (result != run(repo,'rev-parse',parent+'^{tree}').decode().strip() or b'neverallow' not in run(repo,'show',result+':private/init.te')):
        raise ValueError('Expected platform neverallow restoration')
    print(info['path'], 'changed',len(changed),'residual files',len(residual),flush=True)
    if residual:
        raise ValueError('Unresolved markers in '+str(sorted(set(residual))))
    return {'path':info['path'],'revision':head,'clean_candidate_tree':result,'changed_files':len(changed)}, patch

def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('output',type=Path)
    ap.add_argument('--source',type=Path,help='Full pinned Android checkout. Without it use temporary public clones.')
    args=ap.parse_args()
    if args.output.exists():
        ap.error('Choose an unused output folder')
    results=[]
    patches={}
    for name, info in PROJECTS.items():
        with tempfile.TemporaryDirectory() as scratch:
            repo=(args.source/info['path']).resolve() if args.source else None
            item,patch=restore(name,info,repo,Path(scratch))
            results.append(item)
            patches[name.split('/')[1]+'.patch']=patch
    args.output.mkdir(parents=True)
    for file,data in patches.items():
        (args.output/file).write_bytes(data)
    (args.output/'report.json').write_text(json.dumps({'release_approved':False,'projects':results},indent=2)+'\n')
    print('Review candidates only. Whole tree and binary audit still required.')

if __name__=='__main__':
    main()
