# Drives the release build on an emulator: opens a page with streams, uses Grabber and "Download from a link".
import io
from PIL import Image
import subprocess, time, re, os, sys, xml.etree.ElementTree as E
OUT='out'; os.makedirs(OUT+'/pictures',exist_ok=True)
log=open(OUT+'/log.txt','w')
def say(*a):
    s=' '.join(map(str,a)); print(s,flush=True); log.write(s+'\n'); log.flush()
def adb(*a,t=60):
    try: return subprocess.run(['adb',*a],capture_output=True,timeout=t).stdout.decode('utf8','replace')
    except subprocess.TimeoutExpired: return ''
def sh(c,t=60): return adb('shell',c,t=t)
n=0
def alive():
    if 'device' in adb('devices').replace('List of devices',''): return
    say('THE EMULATOR DIED'); sys.exit(1)
def front(): return P in sh("dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity'")
def gone(where):
    if front(): return False
    say('THE APP IS GONE:',where); say(sh(f'dumpsys activity exit-info {P}')[:3000]); say('crash:',adb('logcat','-b','crash','-d')[-5000:])
    return True
def shot(name):
    global n; n+=1; alive()
    p=f'{OUT}/pictures/{n:03d}-{name}.jpg'
    raw=subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True,timeout=60).stdout
    try: Image.open(io.BytesIO(raw)).convert('RGB').save(p,quality=90)
    except Exception as e: say('no picture:',name,e)
def nodes():
    for _ in range(6):
        sh('rm -f /sdcard/w.xml; uiautomator dump /sdcard/w.xml')
        x=adb('exec-out','cat','/sdcard/w.xml')
        if x.startswith('<?xml'):
            out=[]
            for e in E.fromstring(x).iter('node'):
                t=e.get('text') or ''; d=e.get('content-desc') or ''
                if t or d:
                    b=list(map(int,re.findall(r'-?\d+',e.get('bounds')))); out.append((t,d,b))
            return out
        time.sleep(1.5)
    return []
def texts(): return [t or '['+d+']' for t,d,_ in nodes()]
def find(want,exact=False,last=False):
    hits=[b for t,d,b in nodes() if (want in (t,d) if exact else (want.lower() in t.lower() or want.lower() in d.lower())) and b[2]>b[0] and b[3]>b[1]]
    return (hits[-1] if last else hits[0]) if hits else None
def tap(want,exact=False,wait=20,last=False,need=True):
    end=time.time()+wait
    while time.time()<end:
        b=find(want,exact,last)
        if b:
            sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(1.5); say('tapped',want); return True
        time.sleep(1)
    if need: say('NOT FOUND:',want,'| on screen:',texts()[-25:]); shot('missing-'+re.sub(r'\W+','-',want))
    return False
def files(): return sh('ls -lR /sdcard/Download')
def finished(count,wait=150):
    end=time.time()+wait
    while time.time()<end:
        got=[l for l in sh('find /sdcard/Download -type f').split('\n') if l.strip() and '.pending' not in l]
        if len(got)>=count: say('files:',got); return True
        time.sleep(3)
    say('STILL WAITING, files:',files()); return False
adb('logcat','-G','16M'); LC=subprocess.Popen(['adb','logcat'],stdout=open(OUT+'/logcat-all.txt','w'))
P='io.github.bhasmaasur.cookies.browser'
for k in ('window_animation_scale','transition_animation_scale','animator_duration_scale'): sh(f'settings put global {k} 0')
say('install:',adb('install','-r','signed.apk',t=300).strip())
sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS')
say(sh(f"dumpsys package {P} | grep -E 'versionName|versionCode|primaryCpuAbi'"))
sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(15); shot('start'); say(texts())
HOST='http://10.0.2.2:8000'
def page(u):
    sh(f"am start -a android.intent.action.VIEW -d '{u}' -p {P}"); time.sleep(8)
    if find('Open it anyway'): shot('not-secure'); tap('Open it anyway'); time.sleep(6)
def count(): return len([l for l in sh('find /sdcard/Download -type f').split('\n') if l.strip() and '.pending' not in l])
def row(name): return tap(name,last=True,wait=10)
def grab(name,quality=None):
    c=count(); row(name); time.sleep(2); shot('sheet-'+name.split('.')[0]); say('CHOICES:',[t for t in texts() if t][-14:])
    if quality: tap(quality,exact=True,last=True,wait=8); time.sleep(1); shot('picked-'+quality)
    say('button:',[t for t in texts() if t.startswith('Download')][-1:]); tap('Download'+(' '+quality if quality else ''),last=True,wait=8); time.sleep(3); shot('added'); finished(c+1,90)
def alive_now(): return 'device' in adb('devices').replace('List of devices','')
def restart(gpu='swangle_indirect'):
    say('THE EMULATOR DIED, starting it again:',subprocess.run('sudo dmesg | tail -4; free -m | head -2',shell=True,capture_output=True,text=True).stdout)
    env=dict(os.environ,ANDROID_AVD_HOME=os.getcwd()+'/avd')
    subprocess.run('rm -f avd/phone.avd/*.lock',shell=True)
    subprocess.Popen([os.environ['ANDROID_HOME']+'/emulator/emulator','-avd','phone','-no-window','-no-audio','-no-boot-anim','-no-snapshot','-memory','4096','-gpu',gpu],stdout=open('emulator.log','a'),stderr=subprocess.STDOUT,env=env)
    try: subprocess.run(['adb','wait-for-device','shell','while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done'],timeout=300)
    except subprocess.TimeoutExpired:
        say('it does not come back with',gpu); subprocess.run('pkill -f qemu-system',shell=True); time.sleep(5)
        return restart('swiftshader_indirect') if gpu!='swiftshader_indirect' else sys.exit(1)
    time.sleep(15)
