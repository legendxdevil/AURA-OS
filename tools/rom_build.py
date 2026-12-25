"""Prepare and check a private AURA ROM build. Never flash a phone or change signing."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import platform
import re
import shutil
import subprocess
import sys
from xml.etree import ElementTree as ET
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
SPEC = json.loads((ROOT/'device/sweet.lock.json').read_text())
# Isolated candidate tree IDs from GitHub Actions run 51629868047.
REVIEW = {
    "packages/apps/Settings": [
        "61a59e5e57465b4f1bda0a3149325f7c7ec7a24d",
        "8718c4a02a2ffc4e939ff9aa074ee57add3b3f2d"
    ],
    "frameworks/base": [
        "8c017a40138e42542088ddb5bb898072a6e23735",
        "2d3c24600f3144ad14786b70ba827ccfad13ef68"
    ],
    "external/bouncycastle": [
        "73eb549c17dbc1c7e01170d7e6733996bcf394de",
        "75265de075f9856708abf57c0bbe31e808c2531e"
    ],
    "system/core": [
        "80305f011094c4cabf2e5a2df699b7089fad5bc2",
        "a501ddc4ddcf085799049e59623bc30bdfb2e5b9"
    ],
    "vendor/custom": [
        "d4da49c0bf8b3bb76dfd1b9e3357a863d80c1cb5",
        "cab7dcfc615787e0c9e4a01181ed4366a515ae99"
    ],
    "device/custom/sepolicy": [
        "02fd02bdd521ff2dd38e6215a3f9ae64fbbc9055",
        "45b80b56d85326f9a9e3afd55f7acb47b4315b43"
    ],
    "system/sepolicy": [
        "b74a4440f9232ecd8783279f93eed3d554c4249e",
        "109f9f7328f79464275954593c10f97a36fcf324"
    ]
}
LINEAGE = '63329e49656667207849e1fd4a64a78deb447c53'
BUILD = '1ea870a98a2343b6d353774844b03dfed771239d'
PLATFORM = {k:v[0] for k,v in REVIEW.items()}
PLATFORM.update({'vendor/lineage':LINEAGE, 'build/make':BUILD})
DEVICE = {s['path']:s['commit'] for s in SPEC['sources']}
DEVICE['hardware/xiaomi']=SPEC['xiaomiHardware']
DEVICE.update({s['target_path']:s['commit'] for s in SPEC['unverifiedVendor']})

def require(test, message):
    if not test:
        raise ValueError(message)

def verify_stage(folder):
    expected = {'BUILD.txt','ROM.md','sweet.lock.json','sweet.xml','vendor/aura/Android.bp',
                'vendor/aura/AndroidProducts.mk','vendor/aura/AuraShell.apk',
                'vendor/aura/aura.mk','vendor/aura/aura_sweet.mk'}
    found=set()
    for line in (folder/'SHA256SUMS').read_text().splitlines():
        digest, sep, path=line.partition('  ./')
        require(sep and path in expected and path not in found,'unexpected checksum entry')
        file=folder/path
        require(not file.is_symlink() and file.resolve().is_relative_to(folder.resolve()),'unsafe stage path')
        require(hashlib.sha256(file.read_bytes()).hexdigest()==digest,'changed file: '+path)
        found.add(path)
    require(found==expected,'incomplete checksums')
    require({str(x.relative_to(folder)) for x in (folder/'vendor/aura').iterdir()} ==
            {p for p in expected if p.startswith('vendor/aura/')},'unexpected product content')
    require(json.loads((folder/'sweet.lock.json').read_text())==SPEC,'device pin mismatch')
    require((folder/'sweet.xml').read_text().strip()==manifest_source().strip(),'manifest mismatch')
    product=(folder/'vendor/aura/aura_sweet.mk').read_text()
    require('PRODUCT_NAME := aura_sweet' in product and 'BuildFingerprint' not in product
            and 'BuildDesc' not in product,'invalid product identity')
    require('$(call inherit-product, vendor/aura/aura.mk)' in product.splitlines(),'missing AURA product import')
    for source, staged in [('Android.bp.in','Android.bp'),('aura.mk','aura.mk')]:
        require((folder/'vendor/aura'/staged).read_bytes() == (ROOT/'android/rom'/source).read_bytes(),
                'unreviewed product configuration')
    with ZipFile(folder/'vendor/aura/AuraShell.apk') as apk:
        require(apk.testzip() is None and apk.getinfo('lib/arm64-v8a/libaura.so').file_size>0,'invalid APK')

def manifest_source():
    from stage_rom import manifest
    return manifest()

def local_manifest():
    tree=ET.fromstring(manifest_source())
    for path,rev in sorted(PLATFORM.items()):
        ET.SubElement(tree,'extend-project',path=path,name=project_name(path),revision=rev)
    ET.indent(tree)
    return ET.tostring(tree,encoding='unicode')

def project_name(path):
    return 'PixelOS-AOSP/android_'+({'build/make':'build'}.get(path,path.replace('/','_')))

def git(folder,*args):
    return subprocess.check_output(['git','-C',str(folder),*args],text=True).strip()

def check_project(folder, head, tree=None):
    require(folder.is_dir(),'missing project directory')
    require(Path(git(folder,'rev-parse','--show-toplevel')).resolve()==folder.resolve(),'unexpected worktree')
    require(git(folder,'rev-parse','HEAD')==head,'source revision mismatch')
    require(not git(folder,'ls-files','--others','--exclude-standard'),'untracked content')
    require(not git(folder,'diff','--name-only'),'unstaged changes')
    if tree:
        require(git(folder,'write-tree')==tree,'reviewed candidate tree mismatch')
    else:
        require(not git(folder,'diff','--cached','--name-only'),'staged changes')

def inspect(root, stage):
    issues=[]
    if platform.system()!='Linux' or platform.machine()!='x86_64': issues.append('64-bit x86 Linux required')
    # Pre-existing sources consume the checkout portion of the host sizing estimate.
    minimum = 150 if (root/'.repo/manifests').is_dir() else 400
    if shutil.disk_usage(root).free < minimum*1_000_000_000:
        issues.append(f'less than {minimum} GB free for this build stage')
    mem=os.sysconf('SC_PAGE_SIZE')*os.sysconf('SC_PHYS_PAGES')
    cap=Path('/sys/fs/cgroup/memory.max')
    if cap.is_file() and cap.read_text().strip().isdigit():
        mem=min(mem,int(cap.read_text().strip()))
    if mem<64_000_000_000: issues.append('less than 64 GB RAM')
    for cmd in ('git','repo','bash'):
        if not shutil.which(cmd): issues.append('missing '+cmd)
    for path,rev in {'.repo/manifests':SPEC['manifest'],**DEVICE,**PLATFORM}.items():
        try:
            check_project(root/path,rev,REVIEW[path][1] if path in REVIEW else None)
        except (OSError,ValueError,subprocess.CalledProcessError) as e:
            issues.append(path+' / '+str(e))
    for file in (stage/'vendor/aura').iterdir():
        local=root/'vendor/aura'/file.name
        if not local.is_file() or local.read_bytes()!=file.read_bytes():
            issues.append('missing or different '+file.name)
    if not (root/'build/envsetup.sh').is_file(): issues.append('missing Android environment')
    return issues

def verify_output(out):
    for name in ('boot.img','system.img','product.img'):
        file = out/name
        require(file.is_file() and file.stat().st_size > 0, 'missing '+name)
    shell = out/'product/app/AuraShell/AuraShell.apk'
    require(shell.is_file(),'missing product app')
    with ZipFile(shell) as package:
        require(package.testzip() is None and package.getinfo('AndroidManifest.xml').file_size > 0
                and package.getinfo('classes.dex').file_size > 0, 'invalid installed app')

def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('stage',type=Path)
    ap.add_argument('--checkout',type=Path)
    ap.add_argument('--manifest',action='store_true')
    ap.add_argument('--build',action='store_true',help='Explicit local engineering build only')
    args=ap.parse_args()
    verify_stage(args.stage)
    if args.manifest:
        require(not args.build and not args.checkout,'use manifest separately')
        print(local_manifest())
        return
    if not args.checkout:
        require(not args.build,'--build requires --checkout')
        print('Nine staged files and APK payload verified. No device approval.')
        return
    root=args.checkout.resolve()
    issues=inspect(root,args.stage)
    if issues:
        print(json.dumps({'build_ready':False,'blockers':issues},indent=2))
        sys.exit(2)
    print('Checked selected sources and staging. Release remains unapproved.')
    if args.build:
        subprocess.run(['bash','-c','source build/envsetup.sh && lunch aura_sweet-cp4a-userdebug && m AuraShell bootimage systemimage productimage && test -s "$ANDROID_PRODUCT_OUT/product/app/AuraShell/AuraShell.apk"'],cwd=root,check=True)
        output = Path(os.environ.get('OUT_DIR','out'))
        verify_output(root/output/'target/product/sweet')
        print('Product, system, boot and AURA installation outputs present. No flash or release approval.')

if __name__=='__main__':
    main()
