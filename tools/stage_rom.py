"""Create a fresh ROM staging folder; never edit a synced PixelOS checkout."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
from xml.etree import ElementTree as ET
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
spec = json.loads((ROOT/'device/sweet.lock.json').read_text())

def manifest():
    root = ET.Element('manifest')
    sources = [(s['repo'], s['path'], s['commit'], 'github') for s in spec['sources']]
    sources.append(('PixelOS-AOSP/android_hardware_xiaomi','hardware/xiaomi',spec['xiaomiHardware'],'github'))
    sources += [(s['repository'],s['target_path'],s['commit'],'gitlab') for s in spec['unverifiedVendor']]
    for repo, path, commit, remote in sources:
        if not re.fullmatch('[a-f0-9]{40}',commit):
            raise ValueError('unresolved revision')
        ET.SubElement(root, 'project', name=repo, path=path, remote=remote, revision=commit, upstream='refs/heads/'+spec['branch'])
    ET.indent(root)
    return ET.tostring(root, encoding='unicode')

def product(data):
    blob = hashlib.sha1(b'blob %d' % len(data)+bytes(1)+data).hexdigest()
    if blob != spec['sources'][0]['blobs']['custom_sweet.mk']:
        raise ValueError('Unexpected product revision')
    text=data.decode()
    head, marker, tail=text.partition('PRODUCT_BUILD_PROP_OVERRIDES +=')
    if not marker or len(tail.strip().splitlines())!=3 or 'BuildDesc=' not in tail or 'BuildFingerprint=' not in tail:
        raise ValueError('Review product properties manually')
    if 'PRODUCT_NAME := custom_sweet' not in head or 'BuildFingerprint' in head:
        raise ValueError('Product mismatch')
    return head.replace('PRODUCT_NAME := custom_sweet','PRODUCT_NAME := aura_sweet').rstrip()+'\n\n$(call inherit-product, vendor/aura/aura.mk)\n'

def stage(src, dest, apk):
    text=product(src.read_bytes())
    if apk:
        with ZipFile(apk) as z:
            for entry in ['classes.dex','AndroidManifest.xml','lib/arm64-v8a/libaura.so']:
                if z.getinfo(entry).file_size==0:
                    raise ValueError('Empty APK component')
            if z.testzip():
                raise ValueError('APK ZIP checksum error')
    dest.mkdir(parents=True, exist_ok=False)
    (dest/'sweet.xml').write_text(manifest()+'\n')
    folder = dest/'vendor/aura'
    folder.mkdir(parents=True)
    (folder/'aura_sweet.mk').write_text(text)
    (folder/'AndroidProducts.mk').write_text('PRODUCT_MAKEFILES := $(LOCAL_DIR)/aura_sweet.mk\n')
    shutil.copyfile(ROOT/'android/rom/aura.mk',folder/'aura.mk')
    if apk:
        shutil.copyfile(ROOT/'android/rom/Android.bp.in',folder/'Android.bp')
        shutil.copyfile(apk,folder/'AuraShell.apk')
    print('Staged',folder,'APK included:',bool(apk),'Release approved: false')

if __name__=='__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('upstream',type=Path)
    parser.add_argument('destination',type=Path)
    parser.add_argument('--apk',type=Path)
    args=parser.parse_args()
    stage(args.upstream,args.destination,args.apk)
