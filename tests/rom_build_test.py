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
        (self.vendor/'aura_sweet.mk').write_text('PRODUCT_NAME := aura_sweet\n$(call inherit-product, vendor/aura/aura.mk)')
        with ZipFile(self.vendor/'AuraShell.apk','w') as z:
            z.writestr('lib/arm64-v8a/libaura.so','fixture')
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
