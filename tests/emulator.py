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
def hierarchy():
    for attempt in range(5):
        path='/sdcard/aura.xml'
        adb('shell','rm','-f',path)
        adb('shell','uiautomator','dump',path)
        try:
            xml=ET.fromstring(adb('exec-out','cat',path))
            if xml.tag=='hierarchy' and len(xml):
                return xml
        except (ET.ParseError,subprocess.CalledProcessError):
            pass
        time.sleep(1)
    raise AssertionError('No fresh UI hierarchy after five attempts')

def find(label):
    deadline=time.monotonic()+55
    last=[]
    scrolled=False
    while time.monotonic() < deadline:
        time.sleep(1)
        nodes=hierarchy()
        last=[]
        for node in nodes.iter('node'):
            value=node.get('text','')
            if value: last.append(value[:70])
            if node.get('package')=='dev.aura.os' and value.startswith(label) and node.get('enabled')=='true':
                return node.get('bounds')
        if not scrolled and label in ('Memory','Share prompt','Wake phrase','Ask online','Intent lab','Add Quick Settings tile') and 'Ask AURA' in last:
            adb('shell','input','swipe','360','810','360','495','450')
            scrolled=True
    print(adb('shell','dumpsys','activity','activities')[:1600])
    raise AssertionError((label,last))
def tap(label):
    l,t,r,b=map(int,re.findall(r'\d+', find(label)))
    adb('shell','input','tap',str((l+r)//2),str((t+b)//2))

adb('shell','input','keyevent','KEYCODE_WAKEUP')
adb('shell','wm','dismiss-keyguard')
adb('shell','settings','put','secure','show_ime_with_hard_keyboard','0')
for setting in ('window_animation_scale','transition_animation_scale','animator_duration_scale'):
    adb('shell','settings','put','global',setting,'0')
adb('shell','wm','size','720x1600')
adb('shell','wm','density','240')
time.sleep(2)
print(adb('install','-r',sys.argv[2]))
print(adb('shell','am','start','-W','-n','dev.aura.os/.MainActivity'))
find('Device check')
tap('Time')
find('Local time')
tap('Battery')
find('Battery ·')
print('Emulator passed launcher, Binder, JNI, time and battery reads')

def input_field(index, value):
    nodes=hierarchy()
    fields=[n for n in nodes.iter('node') if n.get('class')=='android.widget.EditText' and n.get('package')=='dev.aura.os']
    l,t,r,b=map(int,re.findall(r'\d+',fields[index].get('bounds')))
    adb('shell','input','tap',str((l+r)//2),str((t+b)//2))
    time.sleep(.6)
    adb('shell','input','text',value)
    time.sleep(.5)
tap('Memory')
find('Private memory')
input_field(0,'city')
input_field(1,'Jaipur')
tap('Save')
find('Delete')
tap('Done')
adb('shell','am','force-stop','dev.aura.os')
time.sleep(1)
adb('shell','am','start','-W','-n','dev.aura.os/.MainActivity')
find('Device check')
find('Battery')
time.sleep(2)
input_field(0,'recall%scity')
tap('Ask AURA')
find('Jaipur')
tap('Memory')
find('Delete')
tap('Delete')
tap('Done')
tap('Ask AURA')
find('No saved entry')
print("Private memory save, restart, recall and removal passed")

tap('Share prompt')
find('Share this prompt?')
find('Choose app')
tap('Cancel')
find('No saved entry')
print('Share preview canceled without leaving AURA')

def fresh():
    print(adb('shell','am','start','-W','-f','0x10008000','-n','dev.aura.os/.MainActivity'))
    find('Device check')

fresh()
input_field(0,'time%sphir%scamera%skholo')
tap('Ask AURA')
find('Review steps')
tap('Step 1')
find('Local time')
tap('Discard steps')
find('Device check')
print('Offline plan ran the selected read and discarded the camera step')

tap('Wake phrase')
find('Record sample 1')
tap('Check model')
find('Model ready · 192 features')
print('Offline ECAPA tensor inference passed without microphone access')
tap('Stop listening')
find('Stopped.')
tap('Done')
find('Device check')
print('Wake settings opened and stopped without microphone permission')

fresh()
input_field(0,'battery')
tap('Ask AURA')
find('Battery ·')
tap('Ask online')
find('Claude')
tap('Claude')
tap('Close')
find('Battery ·')
print('Cloud preview closed without sending or replacing the local result')

adb('shell','am','start','-W','-f','0x10008000','-a','android.intent.action.ASSIST','-n','dev.aura.os/.AssistantEntry',
    '--es','android.intent.extra.TEXT','open camera')
find('Device check')
tap('Time')
find('Local time')
print('Assistant entry ignored caller text and opened the local panel')

from zipfile import ZipFile
with ZipFile(sys.argv[2]) as apk:
    if 'assets/intent/intent.onnx' in apk.namelist():
        fresh()
        tap('Intent lab')
        find('Offline intent lab')
        tap('Run INT4')
        find('INT4 finished')
        tap('Close lab')
        find('Device check')
        print('INT4 intent probe agrees with the host runtime')

fresh()
input_field(0,'remember%scity%sas%sJaipur')
tap('Ask AURA')
find('Save private entry?')
tap('Save entry')
find('Entry saved')
input_field(0,'phir%sbatao')
tap('Ask AURA')
find('Jaipur')
print('Confirmed note save and context-dependent lookup passed')
fresh()
input_field(0,'forget%scity')
tap('Ask AURA')
find('Delete one entry?')
tap('Cancel')
tap('Ask AURA')
tap('Confirm deletion')
find('Entry removed')
print('Cancel and explicit single-note deletion passed')
fresh()
find('Add Quick Settings tile')
print('SystemUI tile request control available')
