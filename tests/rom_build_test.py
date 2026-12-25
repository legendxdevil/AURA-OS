"""Fail-closed checks with throwaway inputs; no Android SDK or live repositories needed."""
import hashlib
from pathlib import Path
import sys
import subprocess
import tempfile
import unittest
from zipfile import ZipFile
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import rom_build as rom

class BuildTests(unittest.TestCase):
    def setUp(self):
        tmp=tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root=Path(tmp.name)
        self.stage=self.root/'stage'
        self.vendor=self.stage/'vendor/aura'
        self.vendor.mkdir(parents=True)
        for name in ('Android.bp','AndroidProducts.mk','aura.mk'):
            (self.vendor/name).write_text('fixture')
        for source,target in [('Android.bp.in','Android.bp'),('aura.mk','aura.mk')]:
            (self.vendor/target).write_bytes((rom.ROOT/'android/rom'/source).read_bytes())
        (self.vendor/'AndroidProducts.mk').write_text('PRODUCT_MAKEFILES := $(LOCAL_DIR)/aura_sweet.mk\n')
        (self.vendor/'aura_sweet.mk').write_text("#\n# Copyright (C) 2021-2025 The LineageOS Project\n#\n# SPDX-License-Identifier: Apache-2.0\n#\n\n# Inherit from those products. Most specific first.\n$(call inherit-product, $(SRC_TARGET_DIR)/product/core_64_bit.mk)\nTARGET_SUPPORTS_OMX_SERVICE := false\n$(call inherit-product, $(SRC_TARGET_DIR)/product/full_base_telephony.mk)\n\n# Inherit from sweet device\n$(call inherit-product, device/xiaomi/sweet/device.mk)\n\n# Inherit some common PixelOS stuff.\n$(call inherit-product, vendor/custom/config/common_full_phone.mk)\nTARGET_SCREEN_WIDTH := 1080\nTARGET_SUPPORTS_QUICK_TAP := false\n\nPRODUCT_NAME := aura_sweet\nPRODUCT_DEVICE := sweet\nPRODUCT_BRAND := Xiaomi\nPRODUCT_MODEL := Redmi Note 10 Pro\nPRODUCT_MANUFACTURER := Xiaomi\n\nPRODUCT_GMS_CLIENTID_BASE := android-xiaomi\n\n$(call inherit-product, vendor/aura/aura.mk)\n")
        with ZipFile(self.vendor/'AuraShell.apk','w') as z:
            z.writestr('lib/arm64-v8a/libaura.so','fixture')
            for item in ('classes.dex','AndroidManifest.xml','assets/speaker.onnx'):
                z.writestr(item,'fixture')
        (self.stage/'sweet.lock.json').write_bytes((rom.ROOT/'device/sweet.lock.json').read_bytes())
        (self.stage/'sweet.xml').write_text(rom.manifest_source())
        for name in ('BUILD.txt','ROM.md'):
            (self.stage/name).write_text('fixture')
        self.seal()
    def seal(self):
        lines=[hashlib.sha256(p.read_bytes()).hexdigest()+'  ./'+str(p.relative_to(self.stage))
               for p in self.stage.rglob('*') if p.is_file() and p.name!='SHA256SUMS']
        (self.stage/'SHA256SUMS').write_text('\n'.join(lines)+'\n')
    def test_manifest(self):
        rom.verify_stage(self.stage)
        tree=rom.ET.fromstring(rom.local_manifest())
        self.assertEqual(len(tree.findall('project')),8)
        self.assertEqual(len(tree.findall('extend-project')),9)
        self.assertEqual(len({node.get('path') for node in tree}),17)
    def test_corrupt(self):
        (self.vendor/'AuraShell.apk').write_bytes(b'bad')
        with self.assertRaisesRegex(ValueError,'changed file'): rom.verify_stage(self.stage)
    def test_fingerprint(self):
        (self.vendor/'aura_sweet.mk').write_text('PRODUCT_NAME := aura_sweet\nBuildFingerprint=fixture')
        self.seal()
        with self.assertRaisesRegex(ValueError,'identity'): rom.verify_stage(self.stage)
    def test_extra(self):
        (self.vendor/'extra.mk').touch()
        with self.assertRaisesRegex(ValueError,'unexpected'): rom.verify_stage(self.stage)
    def test_incomplete(self):
        self.assertIn('missing Android environment',rom.inspect(self.root,self.stage))
    def test_privilege_change(self):
        (self.vendor/'Android.bp').write_text('privileged: true')
        self.seal()
        with self.assertRaisesRegex(ValueError,'unreviewed'):
            rom.verify_stage(self.stage)

    def test_product_output(self):
        for name in ('boot.img','system.img','product.img'):
            (self.root/name).write_bytes(b'fixture')
        with self.assertRaisesRegex(ValueError,'missing product app'):
            rom.verify_output(self.root)
        shell = self.root/'product/app/AuraShell/AuraShell.apk'
        shell.parent.mkdir(parents=True)
        with ZipFile(shell,'w') as archive:
            archive.writestr('classes.dex','fixture')
            archive.writestr('AndroidManifest.xml','fixture')
        rom.verify_output(self.root)
        (self.root/'product.img').unlink()
        with self.assertRaisesRegex(ValueError,'missing product.img'):
            rom.verify_output(self.root)

    def target(self,variant='user',extra=None,missing=None):
        archive=self.root/'bundle.zip'
        with ZipFile(archive,'w') as z:
            z.writestr('SYSTEM/build.prop','ro.build.type='+variant+'\n')
            z.writestr('META/misc_info.txt','fixture')
            for name in ('system','vendor','product','boot'):
                if name!=missing:
                    z.writestr('IMAGES/'+name+'.img','fixture')
            z.write(self.vendor/'AuraShell.apk','PRODUCT/app/AuraShell/AuraShell.apk')
            if extra: z.writestr(extra,'fixture')
        return archive

    def test_archive(self):
        rom.verify_target(self.target(),self.stage)
        for option,reason in [({'variant':'userdebug'},'build type'),({'missing':'vendor'},'vendor.img'),
            ({'extra':'SYSTEM/xbin/su'},'unexpected su'),({'extra':'PRODUCT/priv-app/AuraShell/AuraShell.apk'},'privileged')]:
            with self.assertRaisesRegex(ValueError,reason):
                rom.verify_target(self.target(**option),self.stage)

    def test_resealed_product(self):
        (self.vendor/'AndroidProducts.mk').write_text('OTHER_PRODUCT := surprise')
        self.seal()
        with self.assertRaisesRegex(ValueError,'product definition'):
            rom.verify_stage(self.stage)

    def test_exclude_debug_assets(self):
        with ZipFile(self.vendor/'AuraShell.apk','a') as z:
            z.writestr('assets/intent/intent.onnx','fixture')
        self.seal()
        with self.assertRaisesRegex(ValueError,'debug model'):
            rom.verify_stage(self.stage)

    def test_ota(self):
        archive=self.root/'aura.zip'
        for device,extra,reason in [('sweet','',''),('other','','device'),('sweet','pre-build=old','incremental'),
                                    ('sweet','pre-device=other','invalid')]:
            with ZipFile(archive,'w') as z:
                z.writestr('META-INF/com/android/metadata',
                    f'pre-device={device}\nota-type=AB\npost-build=test\npost-build-incremental=1\n{extra}')
                z.writestr('payload.bin',b'fixture')
                z.writestr('payload_properties.txt','test')
            if reason:
                with self.assertRaisesRegex(ValueError,reason):
                    rom.verify_ota(archive)
            else:
                report=rom.verify_ota(archive)
                self.assertFalse(report['release_approved'])
                self.assertEqual(report['sha256'],hashlib.sha256(archive.read_bytes()).hexdigest())

    def test_source(self):
        g=lambda *args:rom.git(self.root,*args)
        g('init','-q')
        g('add','stage')
        g('-c','user.name=fixture','-c','user.email=fixture@example.invalid','commit','-qm','fixture')
        rev=g('rev-parse','HEAD')
        original=g('write-tree')
        rom.check_project(self.root,rev,original)
        with self.assertRaisesRegex(ValueError,'revision'): rom.check_project(self.root,'0'*40)
        (self.vendor/'aura.mk').write_text('unreviewed')
        with self.assertRaisesRegex(ValueError,'unstaged'): rom.check_project(self.root,rev,original)
        g('add','stage')
        with self.assertRaisesRegex(ValueError,'candidate'): rom.check_project(self.root,rev,original)

if __name__=='__main__':
    unittest.main()
