import subprocess,time,re,os,json,xml.etree.ElementTree as E
os.makedirs('out/pictures',exist_ok=True); log=open('out/log.txt','w')
P='io.github.bhasmaasur.cookies.browser'; n=0
def say(*a):
    s=' '.join(map(str,a)); print(s,flush=True); log.write(s+'\n'); log.flush()
def adb(*a,t=90):
    try: return subprocess.run(['adb',*a],capture_output=True,timeout=t).stdout.decode('utf8','replace')
    except subprocess.TimeoutExpired: return ''
def sh(c,t=90): return adb('shell',c,t=t)
if os.environ.get('PLAY'): P+='.play'
adb('logcat','-G','16M'); LC=subprocess.Popen(['adb','logcat','-v','threadtime'],stdout=open('out/logcat.txt','w'))
def shot(name):
    global n; n+=1
    d=subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True,timeout=60).stdout
    open(f'out/pictures/{n:03d}-{name}.png','wb').write(d)
def nodes():
    for _ in range(4):
        sh('rm -f /sdcard/w.xml; uiautomator dump /sdcard/w.xml'); x=adb('exec-out','cat','/sdcard/w.xml')
        if x.startswith('<?xml'):
            return [(e.get('text') or '',e.get('content-desc') or '',list(map(int,re.findall(r'-?\d+',e.get('bounds'))))) for e in E.fromstring(x).iter('node') if e.get('text') or e.get('content-desc')]
        time.sleep(1)
    return []
def texts(): return [t or '['+d+']' for t,d,_ in nodes()]
def find(w,exact=False):
    for t,d,b in nodes():
        if ((w in (t,d)) if exact else (w.lower() in t.lower() or w.lower() in d.lower())) and b[2]>b[0] and b[3]>b[1]+8: return b
def tap(w,exact=False,wait=12):
    end=time.time()+wait
    while time.time()<end:
        b=find(w,exact)
        if b:
            x,y=(b[0]+b[2])//2,(b[1]+b[3])//2
            sh(f'input tap {x} {y}'); say('tapped',w,b); return True
        time.sleep(.7)
    say('NOT FOUND',w,texts()[:40]); return False
def pid(): return sh(f'pidof {P}').strip().split(' ')[0]
def calm():
    for _ in range(5):
        b=find('Wait',True)
        if not b: return
        sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); say('closed a dialog of the test phone'); time.sleep(3)
def start(): sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(9)
def page(u,wait=8):
    sh(f"am start -a android.intent.action.VIEW -d '{u}' -p {P}"); time.sleep(wait)
    if 'http://' in u and find('Open it anyway'): tap('Open it anyway'); time.sleep(5)
def evaluate(js):
    """Asks the page that's shown, over the engine's own debugging."""
    import urllib.request,websocket
    s=re.search(r'@(webview_devtools_remote_\d+)',sh('cat /proc/net/unix'))
    if not s: return 'no devtools'
    adb('forward','tcp:9222','localabstract:'+s[1])
    try:
        L=json.load(urllib.request.urlopen('http://127.0.0.1:9222/json',timeout=10)); out=[]
        for p in L:
            if p.get('type')!='page': continue
            w=websocket.create_connection(p['webSocketDebuggerUrl'],timeout=10,suppress_origin=True)
            w.send(json.dumps({'id':1,'method':'Runtime.evaluate','params':{'expression':'document.visibilityState=="hidden"?null:('+js+')','returnByValue':True}}))
            while True:
                m=json.loads(w.recv())
                if m.get('id')==1: break
            w.close(); out.append((p['url'][:90],m.get('result',{}).get('result',{}).get('value')))
        return [o for o in out if o[1] is not None]
    except Exception as e: return repr(e)
def top():
    '''Where the page starts on the screen, from the phone's own view tree.'''
    x=sh('uiautomator dump /sdcard/w.xml >/dev/null; cat /sdcard/w.xml'); m=re.search(r'class="android.webkit.WebView"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x); return int(m[2]) if m else 130
def fresh(clear=True):
    sh(f'am force-stop {P}')
    if clear: sh(f'pm clear {P}'); sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS')
    start(); calm()
    for w in ('Skip','Not now','Continue','Start','Done'):
        if find(w,True): tap(w,True); time.sleep(1)
def trace(k=40): return adb('logcat','-d','-s','CkTrace:W').splitlines()[-k:]
def done(): time.sleep(2); LC.terminate()

def install(which,keep=False):
    if not keep: adb('uninstall',P,t=120)
    say('install',which,subprocess.run(['adb','install','--no-incremental','-r',which+'.apk'],capture_output=True,text=True,timeout=300).stdout.strip())
    sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS')
def prefs():
    x=sh(f'cat /data/data/{P}/shared_prefs/cookies_settings.xml')
    return {m[1]:(m[2] if m[2] is not None else m[3]) for m in re.finditer(r'name="([^"]+)"(?: value="([^"]*)"|>([^<]*)<)',x)}
KEYS=('theme_mode','search_row','passkeys','offer_account_emails','filter_topics','start','app_icon')
def kept(): p=prefs(); return {k:p.get(k,'(not written)') for k in KEYS}
def brightness():
    """How light the middle of the screen is, 0 to 255."""
    d=subprocess.run(['adb','exec-out','screencap'],capture_output=True,timeout=60).stdout
    import struct; w,h=struct.unpack('<II',d[:8]); b=d[16:] if len(d)==16+w*h*4 else d[12:]
    px=[b[(y*w+x)*4:(y*w+x)*4+3] for y in range(h//4,h*3//4,23) for x in range(10,w,37)]
    return sum(sum(q) for q in px)//(3*len(px))
