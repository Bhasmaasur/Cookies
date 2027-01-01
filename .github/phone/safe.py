# What the walks about sign-ins and private tabs share.
from common import *
H='http://10.0.2.2:8000'; X=f'/sdcard/Android/data/{P}/files'; D=f'/data/data/{P}'
def asked(since=0): return open('out/requests.log').read().splitlines()[since:]
def mark(): return len(asked())
def holds(word):
    '''Every file of Cookies that has [word] in it, apart from the web engine's own store.'''
    return [l for l in sh(f'grep -rl {word} {X} {D} 2>/dev/null',120).splitlines() if '/app_webview' not in l and l.strip()]
def files(): return sh(f'find {X} {D}/cache {D}/no_backup/site-answers -type f 2>/dev/null | grep -v -E "WebView|engine/|code_cache" | head -40')
def shade(): return sorted(set(re.findall(r'android\.title=\w+ \((.*?)\)',sh('dumpsys notification --noredact'))))
def menu(w):
    for _ in range(3):
        if tap('Menu',True): time.sleep(2)
        if tap(w): time.sleep(2); return True
    return False
def mid(): sh('input tap 360 700')
def downloads_page(): menu('Downloads'); time.sleep(2); T=texts(); sh('input keyevent 4'); time.sleep(1); return T

def link(u):
    menu('Download from a link'); time.sleep(3); tap('Link',True) or tap('Paste or type a link'); time.sleep(1); sh(f"input text '{u}'"); time.sleep(1); sh('input keyevent 66')
    for _ in range(30):
        time.sleep(3); T=texts()
        if any('My clip' in t for t in T) or any('read' in t.lower() and 'could' in t.lower() for t in T): break
    say('the sheet:',texts()[:30]); typing_done()
    for _ in range(4):
        if find('Start Downloading'): break
        sh('input swipe 360 1150 360 500 400'); time.sleep(1.5)
    shot('sheet'); ok=tap('Start Downloading'); time.sleep(1); return ok
def typing_done():
    '''Puts the keyboard away, if it's there.'''
    if 'mInputShown=true' in sh('dumpsys input_method'): sh('input keyevent 4'); time.sleep(2)
def type_address(u,title):
    for _ in range(3):
        tap('Search or enter address') or tap('Search',True); time.sleep(3); sh(f"input text '{u}'"); time.sleep(2)
        for _ in range(3):
            sh('input keyevent 66'); time.sleep(6)
            if find('Open it anyway'): tap('Open it anyway'); time.sleep(5)
            if find(title): return True
        sh('input keyevent 4'); time.sleep(2)
    say('NOT OPENED',u); return False
def wait_for(n,name,t=150):
    end=time.time()+t
    while time.time()<end:
        L=sh('ls -1 /sdcard/Download/Cookies 2>/dev/null').split('\n')
        if len([l for l in L if l.startswith(name)])>=n: return True
        time.sleep(4)
    return False
def who(m,*parts): return sorted({l.split(' | ')[1] for l in asked(m) if any(p in l for p in parts)})
def kept(): return sh(f'cat {D}/files/downloads.json')[:300] or 'nothing'
def split(L): return {'where other apps could read on older phones':[f for f in L if f.startswith('/sdcard')],'in private storage':[f.replace(D,'') for f in L if not f.startswith('/sdcard')]}
