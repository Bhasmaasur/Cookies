import subprocess,time,re,os,xml.etree.ElementTree as E
os.makedirs('out/phone',exist_ok=True); log=open('out/walk.txt','w')
def say(*a): s=' '.join(map(str,a)); print(s,flush=True); log.write(s+'\n'); log.flush()
def adb(*a,t=90):
    try: return subprocess.run(['adb',*a],capture_output=True,timeout=t).stdout.decode('utf8','replace')
    except subprocess.TimeoutExpired: return ''
def sh(c,t=90): return adb('shell',c,t=t)
import sys
P=sys.argv[1]; n=0
LC=subprocess.Popen(['adb','logcat','-v','threadtime'],stdout=open('out/logcat.txt','w'))
def shot(name):
    global n; n+=1
    open(f'out/phone/{n:02d}-{name}.png','wb').write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True,timeout=60).stdout)
def nodes():
    for _ in range(5):
        sh('rm -f /sdcard/w.xml; uiautomator dump /sdcard/w.xml'); x=adb('exec-out','cat','/sdcard/w.xml')
        if x.startswith('<?xml'): return [(e.get('text') or '',e.get('content-desc') or '',list(map(int,re.findall(r'-?\d+',e.get('bounds'))))) for e in E.fromstring(x).iter('node') if e.get('text') or e.get('content-desc')]
        time.sleep(1)
    return []
def find(w,exact=False):
    for t,d,b in nodes():
        if (w in (t,d)) if exact else (w.lower() in (t+' '+d).lower()): return b
def tap(w,exact=False):
    b=find(w,exact)
    if b: sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); say('tapped',w,b)
    return bool(b)
def start(): sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(8)
def pid(): return sh(f'pidof {P}').strip()
def clock(t): sh(f'date -u {t}; am broadcast -a android.intent.action.TIME_SET'); time.sleep(1)
NOON,EVENING,NIGHT='010206302027.00','010212002027.00','010120002027.00'
sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS')
clock(EVENING); start(); shot('start'); say([t or '['+d+']' for t,d,_ in nodes()][:30])
for w in ('Skip','Not now','Later','Continue','Start','Done'):
    if find(w,True): tap(w,True); time.sleep(2)
first=pid(); time.sleep(3); b=find('Earth, with day'); say('earth',b)
cx,cy,r=(b[0]+b[2])//2,(b[1]+b[3])//2,(b[2]-b[0])//2
tap('Menu',True); time.sleep(2.5); shot('menu'); say(tap('Settings',True) or [t or d for t,d,_ in nodes()]); time.sleep(2.5); tap('Customize'); time.sleep(3); shot('customize-before')
say('light:',tap('Light',True)); time.sleep(3); shot('customize-light')
def home():
    for _ in range(3): sh('input keyevent BACK'); time.sleep(1.2)
    start()
home(); shot('home-light'); say([t or '['+d+']' for t,d,_ in nodes()][:4])
for name,t in (('noon',NOON),('evening',EVENING),('night',NIGHT)):
    clock(t); sh('input keyevent HOME'); time.sleep(1); start(); shot('light-'+name)
# The clock goes on while the page is open: nothing is touched.
clock(NOON); time.sleep(65); shot('light-noon-by-itself')
clock(EVENING); sh('input keyevent HOME'); time.sleep(1); start()
b=find('Earth, with day'); say('earth',b); cx,cy,r=(b[0]+b[2])//2,(b[1]+b[3])//2,(b[2]-b[0])//2
def turn(x1,y1,x2,y2,ms): sh(f'input swipe {x1} {y1} {x2} {y2} {ms}')
turn(cx-r//2,cy,cx+r//2,cy,1200); time.sleep(2); shot('turned-east-west')
turn(cx,cy-r//2,cx,cy+r//3,1200); time.sleep(2); shot('turned-to-the-north')
turn(cx,cy+r//2,cx,cy-r//2,1200); turn(cx,cy+r//2,cx,cy-r//3,1200); time.sleep(2); shot('turned-to-the-south')
# How long each picture takes the app itself while it's flicked round.
sh(f'dumpsys gfxinfo {P} reset')
for k in range(4):
    turn(cx+r//2,cy,cx-r//2,cy+(k%2)*r//4-r//8,350); time.sleep(1.6)
x=sh(f'dumpsys gfxinfo {P} framestats'); cols=None; main=[]; whole=[]
for l in x.splitlines():
    f=l.strip().strip(',').split(',')
    if f[0]=='Flags': cols=f
    elif cols and len(f)>=len(cols)-1 and f[0].isdigit():
        v=dict(zip(cols,map(int,f)))
        if v['SyncQueued']>0 and v['HandleInputStart']>0: main.append((v['SyncQueued']-v['HandleInputStart'])/1e6); whole.append((v['DrawStart'],v['SyncQueued']))
main.sort(); d=sorted((b-a)/1e6 for a,b in whole)
if main: say('pictures',len(main),'the app itself, ms: half under',main[len(main)//2],'most',main[-1],'| drawing: half under',d[len(d)//2],'most',d[-1])
say(sh(f'dumpsys gfxinfo {P} | grep -E "Total frames|Janky|percentile|Slow UI|Slow bitmap|Slow issue|missed"'))
# Untouched, the app asks for no pictures.
time.sleep(16); sh(f'dumpsys gfxinfo {P} reset'); time.sleep(10); say('untouched for ten seconds:',sh(f'dumpsys gfxinfo {P} | grep "Total frames"'))
shot('after-flicks')
turn(cx,b[3]+500,cx,b[3]+120,300); time.sleep(.2); shot('page-beside'); time.sleep(1)
say('same app all along:',first==pid(),first,pid()); say(adb('logcat','-b','crash','-d')[-3000:])
LC.terminate()
