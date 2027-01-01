import subprocess,time,re,os,xml.etree.ElementTree as E
os.makedirs('out/phone',exist_ok=True); log=open('out/walk.txt','w')
def say(*a): s=' '.join(map(str,a)); print(s,flush=True); log.write(s+'\n'); log.flush()
def adb(*a,t=90):
    try: return subprocess.run(['adb',*a],capture_output=True,timeout=t).stdout.decode('utf8','replace')
    except subprocess.TimeoutExpired: return ''
def sh(c,t=90): return adb('shell',c,t=t)
P='io.github.bhasmaasur.cookies.browser'; n=0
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
for mode in ('no','yes'):
    sh(f'cmd uimode night {mode}'); time.sleep(3)
    for name,t in (('noon',NOON),('evening',EVENING),('night',NIGHT)):
        clock(t); sh('input keyevent HOME'); time.sleep(1); start(); shot(f'{"light" if mode=="no" else "dark"}-{name}')
sh('cmd uimode night no'); clock(EVENING); sh('input keyevent HOME'); time.sleep(1); start()
def turn(x1,y1,x2,y2,ms): sh(f'input swipe {x1} {y1} {x2} {y2} {ms}')
turn(cx-r//2,cy,cx+r//2,cy,1200); time.sleep(2); shot('turned-east-west')
turn(cx,cy-r//2,cx,cy+r//3,1200); time.sleep(2); shot('turned-to-the-north')
turn(cx,cy+r//2,cx,cy-r//2,1200); turn(cx,cy+r//2,cx,cy-r//3,1200); time.sleep(2); shot('turned-to-the-south')
# How long each picture takes the app itself while it's flicked round.
sh(f'dumpsys gfxinfo {P} reset')
sh('screenrecord --time-limit 12 --bit-rate 8000000 /sdcard/turn.mp4 &',t=5) if False else subprocess.Popen(['adb','shell','screenrecord --time-limit 12 --bit-rate 8000000 /sdcard/turn.mp4'])
time.sleep(1)
for k in range(4):
    turn(cx+r//2,cy,cx-r//2,cy+(k%2)*r//4-r//8,350); time.sleep(1.6)
time.sleep(5); adb('pull','/sdcard/turn.mp4','out/turn.mp4')
say(sh(f'dumpsys gfxinfo {P} | grep -E "Total frames|Janky|percentile|Slow UI|Slow bitmap|Slow issue|missed"'))
# Untouched, the app asks for no pictures.
time.sleep(16); sh(f'dumpsys gfxinfo {P} reset'); time.sleep(10); say('untouched for ten seconds:',sh(f'dumpsys gfxinfo {P} | grep "Total frames"'))
shot('after-flicks')
turn(cx,b[3]+500,cx,b[3]+120,300); time.sleep(.2); shot('page-beside'); time.sleep(1)
tap('Tabs') or tap('tab'); time.sleep(2); shot('tabs'); sh('input keyevent BACK'); time.sleep(1)
tap('More') or tap('Menu'); time.sleep(2); shot('menu')
if tap('Settings'): 
    time.sleep(2)
    if tap('Customize'): time.sleep(2); shot('customize')
say('same app all along:',first==pid(),first,pid()); say(adb('logcat','-b','crash','-d')[-3000:])
LC.terminate()
