# What the bin in History (or, in the version before it, the button in Settings) takes and what it leaves.
import sys,urllib.request,websocket,hashlib
from common import *
H='http://localhost:8000'; D=f'/data/data/{P}'; OLD=sys.argv[2]=='main'; bad=[]
def check(what,ok,*more):
    say('OK  ' if ok else 'BAD ',what,*more)
    if not ok: bad.append(what)
def ask(js,which='/'):
    """Asks the page in front."""
    s=re.search(r'@(webview_devtools_remote_\d+)',sh('cat /proc/net/unix'))
    if not s: return None
    adb('forward','tcp:9222','localabstract:'+s[1])
    for p in json.load(urllib.request.urlopen('http://127.0.0.1:9222/json',timeout=10)):
        if p.get('type')!='page' or which not in p['url']: continue
        try:
            w=websocket.create_connection(p['webSocketDebuggerUrl'],timeout=8,suppress_origin=True)
            w.send(json.dumps({'id':1,'method':'Runtime.evaluate','params':{'expression':'document.visibilityState=="hidden"?null:('+js+')','returnByValue':True,'awaitPromise':True}}))
            while True:
                m=json.loads(w.recv())
                if m.get('id')==1: break
            w.close(); v=m.get('result',{}).get('result',{}).get('value')
            if v is not None: return v
        except Exception as e: say('   (asking a page:',repr(e)[:120]+')')
STATE="""(async()=>JSON.stringify({title:document.title,cookie:document.cookie,local:localStorage.getItem('kept'),session:sessionStorage.getItem('kept'),databases:(await indexedDB.databases()).map(d=>d.name),caches:self.caches?await caches.keys():'no',workers:navigator.serviceWorker?(await navigator.serviceWorker.getRegistrations()).length:'no',copy:window.copy,steps:history.length}))()"""
def state(note):
    v=json.loads(ask(STATE) or '{}'); say('  ',note,v); return v
def own():
    """Cookies' own files: what each holds, in short."""
    out={}
    for f in ('files/bookmarks.json','files/passwords.enc','files/downloads.json','files/accounts.json','files/history.json'):
        b=adb('exec-out','cat',f'{D}/{f}') if f in sh(f'cd {D}; ls {f} 2>/dev/null') else ''
        out[f]=(len(b),hashlib.sha1(b.encode()).hexdigest()[:8]) if b else None
    out['saved file']=sh('ls -la /sdcard/Download/Cookies 2>/dev/null | grep holiday').strip()[-60:]
    return out
def prefs():
    x=sh(f'cat {D}/shared_prefs/cookies_settings.xml'); return {m[1]:(m[2] if m[2] is not None else m[3] or '') for m in re.finditer(r'name="([^"]+)"(?: value="([^"]*)"|>([^<]*)<)',x)}
def menu(w):
    for _ in range(3):
        if tap('Menu',True): time.sleep(2)
        if tap(w,True) or tap(w): time.sleep(2.5); return True
def back(): sh('input keyevent BACK'); time.sleep(1.5)
def home_again():
    for _ in range(4):
        if find('Menu',True): return
        back()
def size(): return sh(f'du -sk {D}/cache/WebView {D}/app_webview/Default 2>/dev/null').split()[0::2]
adb('reverse','tcp:8000','tcp:8000'); fresh(); say('== a private tab, before any other page'); menu('New private tab'); time.sleep(4); say(texts()[:14]); tap('Search or enter address') or tap('Search',True); time.sleep(2); sh(f"input text '{H}/in'"); sh('input keyevent 66'); time.sleep(8)
if find('Open it anyway'): tap('Open it anyway'); time.sleep(6)
state('private'); shot('private')
def everywhere(js):
    out=[]
    adb('forward','tcp:9222','localabstract:'+re.search(r'@(webview_devtools_remote_\d+)',sh('cat /proc/net/unix'))[1])
    for p in json.load(urllib.request.urlopen('http://127.0.0.1:9222/json',timeout=10)):
        if p.get('type')!='page' or 'localhost' not in p['url']: continue
        w=websocket.create_connection(p['webSocketDebuggerUrl'],timeout=8,suppress_origin=True); w.send(json.dumps({'id':1,'method':'Runtime.evaluate','params':{'expression':js,'returnByValue':True,'awaitPromise':True}}))
        while True:
            m=json.loads(w.recv())
            if m.get('id')==1: break
        w.close(); out.append(m.get('result',{}).get('result',{}).get('value'))
    return out
page(H+'/in',9); a=state('a normal tab, after the private one'); ask("(location.reload(),1)"); time.sleep(6); b=state('loaded again'); check('the file comes from the cache',a['copy']==b['copy'])
say('every page, its copy and cookie:',everywhere('window.copy+" "+document.cookie'))
if OLD: menu('Settings'); tap('Privacy & security',True); time.sleep(2.5); tap('Clear browsing data now',True); time.sleep(2); tap('Clear',True)
else: menu('History'); tap('Clear browsing data',True); time.sleep(2); tap('Everything',True); time.sleep(1); tap('Clear',True)
time.sleep(5); say('every page, its copy and cookie:',everywhere('window.copy+" "+document.cookie')); home_again(); ask("(location.reload(),1)"); time.sleep(7); c=state('loaded again'); check('the cached file was asked for again',c['copy']!=a['copy'],a['copy'],c['copy']); check('signed out',c['cookie']=='')
b=count(); sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(3); T=texts(); say(T)
say('BAD: '+'; '.join(bad) if bad else 'ALL OK'); done()
