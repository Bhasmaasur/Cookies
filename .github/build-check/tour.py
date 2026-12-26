# Walks through every screen of the app and takes a picture of each, in light and dark.
from phone import *
import subprocess, time, re, os, sys, traceback
def back(n=1):
    for _ in range(n): sh('input keyevent 4'); time.sleep(1.2)
def menu(item):
    ok=tap('Menu',exact=True,last=True,wait=8)
    if ok and find(item,exact=True) is None: sh('input swipe 760 1500 760 700 250'); time.sleep(1)
    return ok and tap(item,exact=True,last=True,wait=6)
def down(a=1800,b=700,ms=350): sh(f'input swipe 540 {a} 540 {b} {ms}'); time.sleep(1.6)
def up(): sh('input swipe 540 900 540 1700 250'); time.sleep(1.4)
def start(): sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(5)
def part(name,f,again=False):
    if not front(): start()
    try: f()
    except SystemExit:
        # The emulator's own renderer gives up now and then: once more, from the start of this part.
        if again: raise
        restart(); start(); part(name,f,True)
    except Exception as e: say('PART FAILED',name,traceback.format_exc()[-800:])
def theme(which):
    menu('Customize'); time.sleep(1.5); tap(which,exact=True,wait=6); time.sleep(1.5); shot(which+'-customize-1')
    down(); shot(which+'-customize-2'); down(); down(); down(); shot(which+'-customize-3'); back()
def tabbtn():
    hit=[b for t,d,b in nodes() if re.fullmatch(r'\d+',t) and (b[1]>2050 or b[3]<360)]
    if hit: b=hit[-1]; sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(2)
    else: say('NOT FOUND: tabs button')
def web(w):
    page(HOST+'/article.html'); time.sleep(4); shot(w+'-page'); down(1700,900); time.sleep(2); shot(w+'-page-scrolled'); up(); time.sleep(1); shot(w+'-page-up')
    tap('Menu',exact=True,last=True); time.sleep(1); shot(w+'-menu'); back()
    tap('10.0.2.2',wait=6); time.sleep(2); back(2); shot(w+'-after-editor')
    menu('Find in page'); time.sleep(1.5); shot(w+'-find-empty'); sh("input text 'dough'"); time.sleep(2.5); shot(w+'-find'); tap('Close find in page',wait=4,need=False); time.sleep(1)
    page(HOST+'/dark.html'); time.sleep(3); shot(w+'-dark-page'); tap('Menu',exact=True,last=True,wait=5); time.sleep(1); shot(w+'-dark-menu'); back()
def address(w):
    page(HOST+'/article.html'); time.sleep(3); tap('10.0.2.2',wait=6); time.sleep(2); sh("input text 'choc'"); time.sleep(4); shot(w+'-address-typed'); back(2)
def tabs(w):
    page(HOST+'/people.html'); time.sleep(3); tabbtn(); shot(w+'-tabs'); say('TABS:',texts()[:30]); down(1700,1100); shot(w+'-tabs-scrolled')
    tap('More',exact=True,wait=5); time.sleep(1); shot(w+'-tabs-more'); back(); tap('Back to page',wait=5); time.sleep(1)
def home(w):
    page(HOST+'/article.html'); time.sleep(2); menu('New tab'); time.sleep(3); shot(w+'-home')
    tap('Menu',exact=True,last=True); time.sleep(1); shot(w+'-home-menu'); back()
    tap('Accounts',exact=True,wait=5,need=False); time.sleep(1.5); shot(w+'-accounts'); back()
    tap('Choose search engine',wait=4,need=False); time.sleep(1); shot(w+'-engines'); back()
def lib(w):
    for s in ('History','Bookmarks','Passwords','Downloads'):
        page(HOST+'/article.html'); menu(s); time.sleep(2); shot(w+'-'+s.lower())
    page(HOST+'/article.html'); menu('Download from a link'); time.sleep(2); shot(w+'-link')
def link(w):
    page(HOST+'/article.html'); time.sleep(2); [down(1700,1100,900) for _ in range(2)]; time.sleep(1.5); b=find('Watch the film')
    if not b: down(1700,1300,900); b=find('Watch the film')
    if b: sh(f'input swipe {(b[0]+b[2])//2} {(b[1]+b[3])//2} {(b[0]+b[2])//2} {(b[1]+b[3])//2} 900'); time.sleep(2); shot(w+'-link-held'); back()
def grabber(w):
    page(HOST+'/people.html'); time.sleep(5); menu('Grabber'); time.sleep(11); shot(w+'-grabber')
    tap('Select best',last=True,wait=5); time.sleep(1.5); shot(w+'-grabber-best'); tap('Clear',exact=True,last=True,wait=4); time.sleep(1)
    tap('3',exact=True,last=True,wait=5); time.sleep(2); shot(w+'-grabber-versions'); back(); tap('Filter and sort',exact=True,last=True,wait=5); time.sleep(2); shot(w+'-filter')
def film(w):
    # Ten pictures while the page moves: the bar's glass has to keep up.
    page(HOST+'/article.html'); time.sleep(2); sh(f'dumpsys gfxinfo {P} reset')
    p=subprocess.Popen(['adb','shell','input swipe 540 1700 540 500 2500; input swipe 540 700 540 1500 1500']); 
    for i in range(6): shot(w+f'-film-{i}')
    p.wait(); time.sleep(1.5); shot(w+'-film-end'); say('MOVING:',[l.strip() for l in sh(f'dumpsys gfxinfo {P}').split('\n') if 'frames' in l or 'percentile' in l][:8])
def shields(w):
    page(HOST+'/article.html'); time.sleep(2); tap('Shields',wait=5,need=False); time.sleep(1.5); shot(w+'-shields'); back(2)
def bars(w):
    for how in ('Top','Bottom'):
        page(HOST+'/article.html'); menu('Customize'); time.sleep(1)
        for _ in range(5):
            if find(how,exact=True): break
            down(1700,1100)
        tap(how,exact=True,wait=5); time.sleep(1); page(HOST+'/article.html'); time.sleep(3); shot('bar-'+how+'-page'); down(1700,900); up(); shot('bar-'+how+'-page-up')
        page(HOST+'/dark.html'); time.sleep(3); shot('bar-'+how+'-dark')
        menu('New tab'); time.sleep(2); shot('bar-'+how+'-home')
def plain(w):
    page(HOST+'/article.html'); menu('Customize'); time.sleep(1)
    for _ in range(6):
        if find('Liquid glass',exact=True): break
        down(1700,1100)
    tap('Liquid glass',exact=True,wait=5); page(HOST+'/article.html'); time.sleep(3); shot('solid-page'); tap('Menu',exact=True,last=True,wait=5); time.sleep(1); shot('solid-menu'); back(); menu('Settings'); time.sleep(1); shot('solid-settings')
for k in ('window_animation_scale','transition_animation_scale','animator_duration_scale'): pass
part('first',lambda: page(HOST+'/article.html'))
for w in ('Light','Night'):
    for f in (theme,web,film,home,tabs,lib,link,grabber,shields) if w=='Light' else (theme,web,tabs,link): part(f.__name__,lambda: f(w))
part('bars',lambda: bars('')); part('plain',lambda: plain(''))
say('CRASHES:',[l for l in adb('logcat','-b','crash','-d').split('\n') if 'FATAL' in l or 'Exception' in l or 'Cmdline' in l][:20]); say(sh(f'dumpsys activity exit-info {P}')[:3000])
say(sh(f'dumpsys gfxinfo {P} | head -40'))
gone('at the end'); LC.terminate()
