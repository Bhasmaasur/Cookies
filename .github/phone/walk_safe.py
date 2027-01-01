# The lock that's offered, where a sign-in is kept while a video is downloaded, and downloads from a private tab.
from common import *
import media
media.make(); H='http://10.0.2.2:8000'; X=f'/sdcard/Android/data/{P}/files'; D=f'/data/data/{P}'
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
def home():
    for _ in range(3):
        if find('Home',True): break
        sh('input keyevent 4'); time.sleep(1)
    tap('Home',True); time.sleep(3)

# ------------------------------------------------------------------ 3: the lock
say('== lock: a phone without a screen lock'); fresh(); time.sleep(12); say('offered:',bool(find('Lock Cookies?'))); shot('no-screen-lock')
say(sh('locksettings set-pin 1234')); sh(f'am force-stop {P}'); start(); calm(); time.sleep(6)
offered=bool(find('Lock Cookies?')); say('== lock: with one. offered:',offered); shot('lock-offered'); say(texts()[:14])
if offered:
    tap('Not now',True); time.sleep(2); sh(f'am force-stop {P}'); start(); time.sleep(8); say('offered again after Not now:',bool(find('Lock Cookies?'))); say('open:',bool(find('Menu',True)))
    fresh(); time.sleep(6); sh('true')
    say('after a fresh install, offered:',bool(find('Lock Cookies?'))); tap('Lock it',True); time.sleep(4); say('asks:',texts()[:10]); shot('lock-it')
    sh('input text 1234'); time.sleep(1); sh('input keyevent 66'); time.sleep(4); say('after the PIN:',texts()[:8])
    sh(f'am force-stop {P}'); start(); time.sleep(4); say('started again:',texts()[:10]); say('menu in reach while locked:',bool(find('Menu',True))); shot('locked')
    sh('input text 1234'); time.sleep(1); sh('input keyevent 66'); time.sleep(5); say('unlocked:',bool(find('Menu',True)))
say(sh('locksettings clear --old 1234'))

# ------------------------------------------------------- 4: a sign-in, while a video comes in
def link(u):
    menu('Download from a link'); time.sleep(3); tap('Link',True) or tap('Paste or type a link'); time.sleep(1); sh(f"input text '{u}'"); time.sleep(1); sh('input keyevent 66')
    for _ in range(30):
        time.sleep(3); T=texts()
        if any('My clip' in t for t in T) or any('read' in t.lower() and 'could' in t.lower() for t in T): break
    say('the sheet:',texts()[:30]); shot('sheet'); sh('input keyevent 111'); ok=tap('Start Downloading'); time.sleep(1); return ok
def wait_for(n,name,t=200):
    end=time.time()+t
    while time.time()<end:
        L=sh('ls -1 /sdcard/Download/Cookies 2>/dev/null').split('\n')
        if len([l for l in L if l.startswith(name)])>=n: return True
        time.sleep(4)
    return False
say('== sign-in'); fresh(); sh('rm -rf /sdcard/Download/Cookies')
if find('Not now',True): tap('Not now',True)
page(H+'/login?who=you4711',8); say(texts()[:12]); m=mark(); link(H+'/clip.html'); time.sleep(14)
during=holds('you4711'); say('files with the sign-in while it downloads:',during); say('in the folder other apps could read on older phones:',[f for f in during if f.startswith('/sdcard')]); say(files())
say('asked with:',sorted({l.split(' | ')[1] for l in asked(m) if '/slow/' in l or '/clip' in l}))
say('   the phone closes Cookies now'); sh(f'am force-stop {P}'); time.sleep(3); say('left behind:',holds('you4711'))
sh(f'mkdir -p {X}/site/1; echo you4711 > {X}/site/1/known.json; echo you4711 > {D}/cache/site-cookies-9.txt; echo half > {X}/site/1/video.part; chown -R $(stat -c %u {D}) {D}/cache/site-cookies-9.txt {X}/site/1')
start(); time.sleep(6); say('started again:',holds('you4711')); say('what was downloaded of a video stays:',sh(f'ls {X}/site/1'))
say('finished:',wait_for(1,'My clip')); time.sleep(4); say('files with the sign-in after it:',holds('you4711')); say(sh('ls -la /sdcard/Download/Cookies')); say(files())

# ------------------------------------------------------------- 5: from a private tab
say('== private'); fresh(); sh('rm -rf /sdcard/Download/Cookies')
if find('Not now',True): tap('Not now',True)
page(H+'/login?who=you4711',8); menu('New private tab'); time.sleep(4); say(texts()[:12])
tap('Search or enter address') or tap('Search',True); time.sleep(2); sh(f"input text '{H}/login?who=guest42'"); sh('input keyevent 66'); time.sleep(8)
if find('Open it anyway'): tap('Open it anyway'); time.sleep(6)
say(texts()[:12]); m=mark(); mid(); time.sleep(4); say('the question:',texts()[:16]); shot('private-question'); tap('Download',True); time.sleep(7)
say('asked with:',sorted({l.split(' | ')[1] for l in asked(m) if '/paper' in l}))
say('notifications:',shade()); say('Downloads, in the private tab:',downloads_page()[:14]); say('on the list that is kept:',sh(f'cat {D}/files/downloads.json')[:400] or 'nothing'); say(files())
m=mark(); link(H+'/clip.html'); time.sleep(12); say('the video is asked for with:',sorted({l.split(' | ')[1] for l in asked(m) if '/slow/' in l or '/clip' in l}))
say('files with a sign-in:',holds('you4711'),holds('guest42')); say('on the list that is kept:',sh(f'cat {D}/files/downloads.json')[:400] or 'nothing')
say('   to the normal tab'); tap('Tabs',True) or sh('input tap 498 1505'); time.sleep(3); say(texts()[:20]); shot('tabs')
if not tap('Signed in'): sh('input keyevent 4')
time.sleep(3); say('Downloads, in a normal tab:',downloads_page()[:14]); shot('normal')
m=mark(); mid(); time.sleep(4); tap('Download',True); time.sleep(6); say('the same file in the normal tab is asked for with:',sorted({l.split(' | ')[1] for l in asked(m) if '/paper' in l}))
say('notifications:',shade())
say('finished:',wait_for(2,'diary'),wait_for(1,'My clip')); time.sleep(3); say(sh('cd /sdcard/Download/Cookies; for f in diary*; do echo "$f: $(head -1 "$f")"; done; ls -la'))
say('notifications:',shade()); say(adb('logcat','-b','crash','-d')[-3000:]); done()
