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
import io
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
    for name,expected_hash in {
        'AndroidProducts.mk':'780257272901d2dddf881e0be0139ce1f6d3ea2bc7b5403df7c9038d898af31a',
        'aura_sweet.mk':'a91a733d63dd20f4ed33b3900bc832cba2408280e9155d6e3cccacedfb647406',
    }.items():
        require(hashlib.sha256((folder/'vendor/aura'/name).read_bytes()).hexdigest()==expected_hash,
                'unreviewed product definition '+name)
    with ZipFile(folder/'vendor/aura/AuraShell.apk') as apk:
        require(not any(n.startswith('assets/intent/') for n in apk.namelist()),'debug model in release')
        require(all(n in apk.namelist() for n in ('classes.dex','AndroidManifest.xml','assets/speaker.onnx')),
                'incomplete release APK')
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
    product_dir = root/'vendor/aura'
    if product_dir.is_symlink() or (product_dir.is_dir() and
        {x.name for x in product_dir.iterdir()} != {x.name for x in (stage/'vendor/aura').iterdir()}):
        issues.append('unexpected vendor/aura directory contents')
    for file in (stage/'vendor/aura').iterdir():
        local=root/'vendor/aura'/file.name
        if local.is_symlink() or not local.is_file() or local.read_bytes()!=file.read_bytes():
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

def verify_target(path,stage):
    """Check an unsigned engineering target-files archive without extracting it."""
    with ZipFile(path) as bundle:
        names=set(bundle.namelist())
        require(len(names)==len(bundle.infolist()),'duplicate target-files entry')
        for item in ('META/misc_info.txt','IMAGES/boot.img','IMAGES/product.img','IMAGES/system.img','IMAGES/vendor.img'):
            require(item in names and bundle.getinfo(item).file_size>0,'missing '+item)
        app='PRODUCT/app/AuraShell/AuraShell.apk'
        require(app in names and 0<bundle.getinfo(app).file_size<300_000_000,'missing or oversized product app')
        require(not any('/priv-app/AuraShell/' in n for n in names),'privileged AURA copy')
        require(not any(n.endswith('/bin/su') or n.endswith('/xbin/su') for n in names),'unexpected su binary')
        props=[n for n in ('SYSTEM/build.prop','SYSTEM/etc/build.prop') if n in names]
        require(len(props)==1 and bundle.getinfo(props[0]).file_size<2_000_000,'missing system build properties')
        values=bundle.read(props[0]).decode().splitlines()
        require('ro.build.type=user' in values and 'ro.debuggable=1' not in values,'unexpected build type')
        with ZipFile(io.BytesIO(bundle.read(app))) as installed, ZipFile(stage/'vendor/aura/AuraShell.apk') as expected:
            require(not any(n.startswith('assets/intent/') for n in installed.namelist()),'debug assets in target')
            for entry in ('classes.dex','AndroidManifest.xml','assets/speaker.onnx'):
                require(entry in installed.namelist() and installed.getinfo(entry).file_size==expected.getinfo(entry).file_size,
                        'target app entry mismatch')
                require(installed.read(entry)==expected.read(entry),'target app contents changed')
        require(bundle.testzip() is None,'target-files CRC failed')
    print(json.dumps({'target_files_checked':True,'release_approved':False,'flash_authorized':False}))

def verify_ota(path):
    """Structural checks only. A matched device property does not verify signing or boot."""
    with ZipFile(path) as z:
        names=set(z.namelist())
        require(len(names)==len(z.infolist()),'duplicate OTA entries')
        meta='META-INF/com/android/metadata'
        require(meta in names and z.getinfo(meta).file_size<65536,'missing OTA metadata')
        fields={}
        for line in z.read(meta).decode().splitlines():
            key,sep,value=line.partition('=')
            require(sep and key not in fields,'invalid OTA metadata')
            fields[key]=value
        require(fields.get('pre-device')=='sweet','OTA device mismatch')
        require('pre-build' not in fields and 'pre-build-incremental' not in fields,'incremental package')
        require(fields.get('post-build') and fields.get('post-build-incremental'),'missing OTA build identity')
        variant=fields.get('ota-type')
        require(variant in ('AB','BLOCK'),'unknown OTA type')
        required=('payload.bin','payload_properties.txt') if variant=='AB' else ('META-INF/com/google/android/update-binary','META-INF/com/google/android/updater-script')
        for name in required:
            require(name in names and z.getinfo(name).file_size>0,'missing '+name)
        require(z.testzip() is None,'OTA CRC failed')
    digest=hashlib.sha256()
    with path.open('rb') as stream:
        for chunk in iter(lambda:stream.read(4*1024*1024),b''):
            digest.update(chunk)
    return dict(file=path.name,bytes=path.stat().st_size,sha256=digest.hexdigest(),
                ota_type=variant,device=fields['pre-device'],release_approved=False)

def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('stage',type=Path)
    ap.add_argument('--checkout',type=Path)
    ap.add_argument('--manifest',action='store_true')
    ap.add_argument('--build',action='store_true',help='Explicit local engineering build only')
    ap.add_argument('--verify-target',type=Path,help='Inspect an existing target-files archive')
    ap.add_argument('--ota',action='store_true',help='Also generate a local full OTA for review')
    args=ap.parse_args()
    require(not args.ota or args.build,'--ota requires --build')
    verify_stage(args.stage)
    if args.verify_target:
        require(not (args.manifest or args.build or args.checkout),'use --verify-target separately')
        verify_target(args.verify_target,args.stage)
        return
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
        # Android resolves OUT_DIR and product location. Refuse to verify stale target files.
        import tempfile
        with tempfile.TemporaryDirectory() as tmp:
            marker=Path(tmp)/'out'
            subprocess.run(['bash','-c',"""
                set -e
                source build/envsetup.sh
                lunch aura_sweet-cp4a-user
                test "$TARGET_PRODUCT" = aura_sweet
                test "$TARGET_BUILD_VARIANT" = user
                test -n "$ANDROID_PRODUCT_OUT"
                printf '%s' "$ANDROID_PRODUCT_OUT" > "$1"
            """,'aura',str(marker)],cwd=root,check=True)
            out=(root/marker.read_text()).resolve()
            require(out.name=='sweet','unexpected product output')
            pattern='obj/PACKAGING/target_files_intermediates/*target_files*.zip'
            previous={f:f.stat().st_mtime_ns for f in out.glob(pattern)}
            originals={f:f.stat().st_mtime_ns for f in out.glob('*.zip')}
            subprocess.run(['bash','-c',"""
                set -e
                source build/envsetup.sh
                lunch aura_sweet-cp4a-user
                test "$TARGET_BUILD_VARIANT" = user
                test "$(realpath -m "$ANDROID_PRODUCT_OUT")" = "$1"
                m AuraShell bootimage systemimage productimage vendorimage target-files-package "${@:2}"
            """,'aura',str(out)]+(['otapackage'] if args.ota else []),cwd=root,check=True)
            verify_output(out)
            archives=[f for f in out.glob(pattern) if previous.get(f)!=f.stat().st_mtime_ns]
            require(len(archives)==1,'expected exactly one fresh target-files package')
            verify_target(archives[0],args.stage)
            if args.ota:
                packages=[]
                for f in out.glob('*.zip'):
                    if originals.get(f)==f.stat().st_mtime_ns:
                        continue
                    with ZipFile(f) as candidate:
                        if 'META-INF/com/android/metadata' in candidate.namelist():
                            packages.append(f)
                require(len(packages)==1,'expected exactly one fresh full OTA')
                print(json.dumps(verify_ota(packages[0]),indent=2))

if __name__=='__main__':
    main()
