"""Run only against an explicitly selected disposable Android emulator."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

serial = sys.argv[1]
if not re.fullmatch(r'emulator-\d+',serial):
    raise SystemExit('A disposable Android emulator is required')
def adb(*args):
    return subprocess.check_output(['adb','-s',serial,*args],text=True,timeout=45)
def find(label):
    deadline=time.monotonic()+55
    last=[]
    while time.monotonic() < deadline:
        time.sleep(1)
        adb('shell','uiautomator','dump','/sdcard/aura.xml')
        raw=adb('exec-out','cat','/sdcard/aura.xml')
        last=[]
        for node in ET.fromstring(raw).iter('node'):
            value=node.get('text','')
            if value: last.append(value[:70])
            if node.get('package')=='dev.aura.os' and value.startswith(label) and node.get('enabled')=='true':
                return node.get('bounds')
    raise AssertionError((label,last))
def tap(label):
    l,t,r,b=map(int,re.findall(r'\d+', find(label)))
    adb('shell','input','tap',str((l+r)//2),str((t+b)//2))

adb('shell','input','keyevent','KEYCODE_WAKEUP')
adb('shell','wm','dismiss-keyguard')
print(adb('install','-r',sys.argv[2]))
print(adb('shell','am','start','-W','-n','dev.aura.os/.MainActivity'))
find('Device check')
tap('Time')
find('Local time')
tap('Battery')
find('Battery ·')
print('Emulator passed launcher, Binder, JNI, time and battery reads')
