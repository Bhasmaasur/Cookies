
import subprocess,time,re,os,sys,json,io,xml.etree.ElementTree as E
os.makedirs('out/pictures',exist_ok=True); log=open('out/log.txt','w'); W=sys.argv[1]
def say(*a):
    s=' '.join(map(str,a)); print(s,flush=True); log.write(s+'\n'); log.flush()
def adb(*a,t=90):
    try: return subprocess.run(['adb',*a],capture_output=True,timeout=t).stdout.decode('utf8','replace')
    except subprocess.TimeoutExpired: return ''
def sh(c,t=90): return adb('shell',c,t=t)
P='io.github.bhasmaasur.cookies.browser'; n=0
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
def tap(w,exact=False,wait=12,hold=0):
    end=time.time()+wait
    while time.time()<end:
        b=find(w,exact)
        if b:
            x,y=min((b[0]+b[2])//2,b[0]+120),b[1]+min(40,(b[3]-b[1])//2)
            sh(f'input swipe {x} {y} {x} {y} {hold}' if hold else f'input tap {x} {y}'); say('tapped',w,b); return True
        time.sleep(.7)
    say('NOT FOUND',w,texts()[:30]); return False
def pid(): return sh(f'pidof {P}').strip().split(' ')[0]
def calm():
    for _ in range(5):
        b=find('Wait',True)
        if not b: return
        sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); say('closed a dialog of the test phone'); time.sleep(3)
crashes=0
def check(where,before):
    global crashes
    now=pid()
    if before and now!=before:
        crashes+=1; say('*** CRASH',where,'pid',before,'->',now)
        c=adb('logcat','-b','crash','-d'); say(c[-6000:]); adb('logcat','-b','crash','-c')
        say(sh(f'dumpsys activity exit-info {P} | head -40'))
        shot('crash-'+where); start(); return True
    return False
def start():
    sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(9)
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
            w.send(json.dumps({'id':1,'method':'Runtime.evaluate','params':{'expression':'document.visibilityState=="hidden"&&!document.prerendering?null:('+js+')','returnByValue':True}}))
            while True:
                m=json.loads(w.recv())
                if m.get('id')==1: break
            w.close(); out.append((p['url'][:90],m.get('result',{}).get('result',{}).get('value')))
        return [o for o in out if o[1] is not None]
    except Exception as e: return repr(e)
STATE="JSON.stringify({pre:document.prerendering,act:(performance.getEntriesByType('navigation')[0]||{}).activationStart,rules:[...document.querySelectorAll('script[type=speculationrules]')].map(s=>s.textContent.slice(0,300)),title:document.title})"
sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS')
say(sh('dumpsys webviewupdate | head -12'))
calm(); start(); calm(); shot('start'); say(texts()[:25])
for w in ('Skip','Not now','Continue','Start','Done'):
    if find(w,True): tap(w,True); time.sleep(2)
time.sleep(25)
H='http://10.0.2.2:8000/'
def go(name,u,links,hold=0,rest=3):
    b=pid(); page(u); shot(name); say('==',name,evaluate(STATE))
    for l in links:
        b=pid(); time.sleep(rest); say('ahead:',evaluate('document.title+" "+document.prerendering'))
        if not tap(l,hold=hold): break
        time.sleep(5); 
        if check(f'{name}-{l}',b): return True
        say('now:',evaluate(STATE)); shot(name+'-'+re.sub(r'\W+','-',l)[:20])
    return False
A='https://www.jagranjosh.com/general-knowledge/cm-kamal-yojana-status-live-updates-check-payment-status-error-2nd-installment-date-and-more-at-cm-kamal-up-gov-in-lb-206931'
LINKS='''(()=>{const o=[];for(const a of document.querySelectorAll('a[href]')){const r=a.getClientRects()[0];if(!r)continue;const t=a.innerText.trim();if(r.width>50&&r.height>10&&r.top>innerHeight*.2&&r.bottom<innerHeight*.8&&t.length>6)o.push({t:t.slice(0,60),u:a.href,b:a.target,rel:a.rel,x:r.left+Math.min(r.width/2,60),y:r.top+r.height/2,w:innerWidth})}return JSON.stringify(o)})()'''
def links():
    r=evaluate(LINKS)
    for _,v in (r if isinstance(r,list) else []):
        try: L=json.loads(v or '[]')
        except Exception: L=[]
        if L: return L
    return []
RULES='''JSON.stringify({rules:[...document.querySelectorAll('script[type=speculationrules]')].map(s=>s.textContent.slice(0,400)),frames:[...document.querySelectorAll('iframe')].map(f=>f.src.slice(0,90)).slice(0,12),pre:document.prerendering,act:(performance.getEntriesByType('navigation')[0]||{}).activationStart,title:document.title.slice(0,70)})'''
def touch(l,ms=90,dy=0):
    d=720/l['w']; x=int(l['x']*d); y=int(l['y']*d)+TOP+dy
    say('touch',l['t'],'|',l['u'][:110],'target='+l['b'],(x,y)); sh(f'input swipe {x} {y} {x} {y} {ms}')
TOP=0
def top():
    '''Where the page starts on the screen, from the phone's own view tree.'''
    x=sh('uiautomator dump /sdcard/w.xml >/dev/null; cat /sdcard/w.xml'); m=re.search(r'class="android.webkit.WebView"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x); return int(m[2]) if m else 130
if W.startswith('article'):
    ms={'a':60,'b':140,'c':420}[W[-1]]
    for turn in range(5):
        b=pid(); page(A,11+turn); shot('article'); say('== turn',turn,evaluate(RULES))
        if check('open',b): continue
        for k in range(5):
            b=pid(); sh('input swipe 360 1150 360 430 220'); time.sleep(1.6)
            if check(f'scroll {k}',b): break
            L=links(); TOP=top(); say('links here:',[(l['t'],l['b'],l['u'][:80]) for l in L][:8],'top',TOP)
            if not L: continue
            b=pid(); touch(L[(turn+k)%len(L)],ms); time.sleep(6); shot('after')
            if check('link',b): break
            say('now:',evaluate(RULES)); sh('input keyevent 4'); time.sleep(4)
            if check('back',b): break
elif W in('wall','real'):
    WALL='''(()=>{const d=document.createElement('div');d.style.cssText='position:fixed;inset:0;z-index:2147483000;background:#000c';d.innerHTML='<div style="background:#fff;margin:120px 20px;padding:20px"><h2>Ad blocker detected</h2><p>Please disable your ad blocker to continue reading this site.</p><button>I have disabled my ad blocker</button></div>';document.body.append(d);return 'wall shown'})()'''
    for turn in range(7):
        sh(f'am force-stop {P}'); sh(f'pm clear {P}'); start(); calm()
        for w in ('Skip','Not now','Continue','Start','Done'):
            if find(w,True): tap(w,True); time.sleep(1)
        b=pid(); page(H+'wall2.html' if W=='wall' else A,14); say('== turn',turn,evaluate(STATE))
        if W=='real':
            for _ in range(4):
                if links(): break
                sh('input swipe 360 1150 360 560 220'); time.sleep(2)
        # Turns 0, 2, 4, 6 with the wall, 1, 3, 5 without.
        if turn%2==0: say(evaluate(WALL)); time.sleep(7)
        L=links(); TOP=top(); say('links',[(l['t'],l['u'][:80]) for l in L][:5]); shot('before')
        if check('before',b): continue
        L=[l for l in L if l['b']!='_blank'] or L
        if L: touch(L[0],300)
        time.sleep(7); shot('after'); check('tap',b) or say('now:',evaluate(STATE))
elif W=='ahead':
    for turn in range(3):
        for name in ('late','aheadpage','aheadover','aheadplain'):
            sh(f'am force-stop {P}'); sh(f'pm clear {P}'); start(); calm()
            for w in ('Skip','Not now','Continue','Start','Done'):
                if find(w,True): tap(w,True); time.sleep(1)
            b=pid(); page(H+name+'.html',9); L=links(); TOP=top(); say('== turn',turn,name,[(l['t'],l['u']) for l in L]); shot(name)
            if check('before '+name,b): continue
            if L: touch(L[0],90)
            time.sleep(6); shot(name+'-after'); check('tap '+name,b) or say('now:',evaluate(STATE))
elif W=='local':
    for turn in range(3):
        sh(f'am force-stop {P}'); start(); time.sleep(20); page(H+'wall.html',16); shot('wall'); say('== wall',turn,evaluate(STATE)); b=pid()
        tap('Link to two'); time.sleep(6); shot('wall-after'); check('wall',b) or say('now:',evaluate(STATE)); sh(f'pm clear {P}') if turn<2 else 0
    for k in ('none','conservative','moderate','eager','immediate','frames'):
        for hold in (0,350): go(f'{k}-{hold}',H+k+'.html',['Link to two','Link to three','Link to one'],hold)
else:
    L=[l.split() for l in open('.github/crash/sites.txt') if l.strip()]
    for u in L:
        b=pid(); page(u[0],14); shot('site'); say('==',u[0],evaluate(STATE)); 
        if check('open '+u[0],b): continue
        for k in range(6):
            b=pid(); sh('input swipe 360 1130 360 470 250'); time.sleep(4)
            if check(f'scroll {k} '+u[0],b): break
            say('targets:',evaluate('document.title+" "+document.prerendering'))
            r=evaluate("""(()=>{const h=innerHeight;for(const a of document.querySelectorAll('a[href]')){const r=a.getBoundingClientRect();if(r.width>60&&r.height>12&&r.top>h*.25&&r.bottom<h*.75&&a.href.startsWith(location.origin)&&!a.href.includes('#')&&a.innerText.trim().length>8)return JSON.stringify({t:a.innerText.trim(),u:a.href,x:r.left+20,y:r.top+8,w:innerWidth,h:h})}})()""")
            say('link:',r)
            t=next((json.loads(v) for _,v in (r if isinstance(r,list) else []) if v),None)
            if not t: continue
            d=720/t['w']; b=pid()
            # Where the page is on the screen: the bar on top is hidden once you've scrolled.
            off=2400-t['h']*d if False else 130
            sh(f"input swipe {int(t['x']*d)} {int(t['y']*d+off)} {int(t['x']*d)} {int(t['y']*d+off)} 120"); time.sleep(7)
            if check(f'link {t["u"]}',b): break
            say('now:',evaluate(STATE)); shot('after-link')
say('CRASHES:',crashes); time.sleep(2); LC.terminate()
