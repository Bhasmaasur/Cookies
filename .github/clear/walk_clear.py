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
page(H+'/in',9); say(texts()[:10]); state('first page')
say('== things to keep'); menu('Bookmark'); time.sleep(1)
page(H+'/login',8); ask("document.getElementById('u').focus()")
def press(i):
    r=json.loads(ask(f"JSON.stringify((r=>[r.x+r.width/2,r.y+r.height/2,innerWidth,devicePixelRatio])(document.getElementById('{i}').getBoundingClientRect()))",'/login')); y0=top(); sh(f'input tap {int(r[0]*r[3])} {int(y0+r[1]*r[3])}'); time.sleep(2)
press('u'); sh("input text 'sam'"); time.sleep(1); press('p'); sh("input text 'correcthorse'"); time.sleep(1); shot('sign-in'); sh('input keyevent 66'); time.sleep(6)
say(texts()[:20]); shot('save-password'); tap('Save',True,wait=6); time.sleep(3)
sh(f"am start -a android.intent.action.VIEW -d '{H}/file' -p {P}"); time.sleep(5); say(texts()[:16]); tap('Download',True,wait=6); time.sleep(6); home_again()
page(H+'/account',8); before=state('signed in'); page(H+'/other',8); other=state('another page'); page(H+'/account',8); before=state('signed in, again')
def downloads():
    menu('Downloads'); time.sleep(2); T=texts(); back(); home_again(); return [t for t in T if 'holiday' in t]
kept=own(); set0=prefs(); D0=downloads(); say('on the Downloads page:',D0); say('own files:',kept); shot('page')
check('everything is there to begin with',before.get('cookie')=='seen=yes' and 'Sam' in before['title'] and before['local']=='yes' and before['databases']==['shop'] and before['caches']==['shop-v1'] and before['workers']==1 and all((kept[k] or (0,))[0] not in (0,2) for k in ('files/bookmarks.json','files/passwords.enc','files/history.json','saved file')) and bool(D0),kept)
check('a file of the site comes from the cache',before.get('copy')==other.get('copy'))
STAY=('files/bookmarks.json','files/passwords.enc','files/downloads.json','files/accounts.json','saved file')
IGNORE={'session','http_allowed','signin_sites'}
def rest(note):
    now=own(); p=prefs(); check(note+': bookmarks, passwords, downloads and accounts are as they were',all(now[k]==kept[k] for k in STAY),{k:(kept[k],now[k]) for k in STAY if now[k]!=kept[k]})
    d={k:(set0.get(k),p.get(k)) for k in set(set0)|set(p) if set0.get(k)!=p.get(k) and k not in IGNORE}; check(note+': settings are as they were',not [k for k in d if not k.startswith(('stat','blocked','home_','quote','last_','crash'))],{k:str(v)[:80] for k,v in d.items()}); return now
if not OLD:
    say('== History only'); menu('History'); say(texts()[:20]); shot('history'); tap('Clear browsing data',True); time.sleep(2); say(texts()); shot('choices'); tap('Clear',True); time.sleep(3); say(texts()[:8]); shot('history-empty')
    now=rest('History only'); check('the history is gone',now['files/history.json'] is None,now['files/history.json'])
    say('== the bin with no history'); tap('Clear browsing data',True); time.sleep(2); say(texts()); shot('choices-empty'); tap('Cancel',True); time.sleep(1); home_again()
    s=state('the open page'); check('still signed in, with everything of the site',{k:v for k,v in s.items() if k!='steps'}=={k:v for k,v in before.items() if k!='steps'})
    page(H+'/other',8); s=state('the next page'); check('and on the next page',"Sam" in s['title'] and s['copy']==before['copy'])

def count():
    '''The button with the number of tabs on it, at the bottom.'''
    L=[b for t,d,b in nodes() if re.fullmatch(r'\d+',t or d) and b[1]>1300]; say('   tabs:',[t or d for t,d,b in nodes() if re.fullmatch(r'\d+',t or d)]); return L[0]
def hold(w):
    b=count(); x,y=(b[0]+b[2])//2,(b[1]+b[3])//2; sh(f'input swipe {x} {y} {x} {y} 900'); time.sleep(2); return texts()
say('== a closed tab'); page(H+'/other?closed',8); T=hold('Tabs'); say(T[:14]); tap('Close this tab',True); time.sleep(3); T=hold('Tabs'); say(T[:14]); check('there is a closed tab to begin with','Closed tabs' in T); shot('closed-tabs'); back(); home_again()
page(H+'/account?front',8); front=state('the page in front'); say('kept by the engine, in KB:',size())
say('== everything'); m=len(open('out/requests.log').read().splitlines())
if OLD:
    menu('Settings'); tap('Privacy & security',True); time.sleep(2.5); tap('Clear browsing data now',True); time.sleep(2); say(texts()); shot('old-question'); tap('Clear',True)
else:
    menu('History'); tap('Clear browsing data',True); time.sleep(2); tap('Everything',True); time.sleep(1); say(texts()); shot('everything-chosen')
    check('choosing it clears nothing yet',own()['files/history.json'] is not None)
    tap('Clear',True)
time.sleep(.7); shot('everything-done'); say(texts()[:10]); time.sleep(4); now=rest('Everything'); check('the history is gone',now['files/history.json'] is None,now['files/history.json']); home_again()
say('kept by the engine, in KB:',size()); s=state('the page in front, not touched yet'); shot('front-after')
check('nothing of the site is left',s.get('cookie')=='' and not s.get('local') and not s.get('databases') and not s.get('caches') and not s.get('workers'),s)
check('Back leads nowhere',s.get('steps')==1,s.get('steps'))
check('the Downloads page is as it was',downloads()==D0); T=hold('Tabs'); say(T[:14]); check('no closed tabs','Closed tabs' not in T); shot('closed-tabs-after'); back(); home_again()
say('== the open tab goes on'); b=find('Refresh') or find('Reload'); say('reload',b); ask("(location.reload(),1)"); time.sleep(7); s=state('loaded again'); check('signed out','Signed out' in s['title']); check('the cached file was asked for again',s['copy']!=front['copy'],front['copy'],s['copy']); shot('front-reloaded')
page(H+'/in',9); page(H+'/account',8); s=state('signed in once more'); check('signing in works again','Sam' in s['title'])
say('== the private tab'); b=count(); sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(3); say(texts()[:30]); shot('tabs')
say('== Everything again, then the phone closes Cookies at once'); home_again()
if OLD: menu('Settings'); tap('Privacy & security',True); time.sleep(2.5); tap('Clear browsing data now',True); time.sleep(2); tap('Clear',True)
else: menu('History'); tap('Clear browsing data',True); time.sleep(2); tap('Everything',True); time.sleep(1); tap('Clear',True)
time.sleep(1.5); sh(f'am force-stop {P}'); time.sleep(2); start(); time.sleep(4); home_again(); menu('History'); T=texts(); say(T[:12]); check('the history stays empty','No history yet' in T); home_again()
page(H+'/other',8); s=state('after a restart'); check('still signed out','Signed out' in s['title'])
say('crashes:',adb('logcat','-b','crash','-d')[-3000:] or 'none'); say('BAD: '+'; '.join(bad) if bad else 'ALL OK'); done()
