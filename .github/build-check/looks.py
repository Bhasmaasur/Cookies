# Puts on one look after another and takes a picture of each: home, settings, a page, in light, dark and Night.
from phone import *
import subprocess, time, re, traceback
def back(n=1):
    for _ in range(n): sh('input keyevent 4'); time.sleep(1.2)
def menu(item):
    ok=tap('Menu',exact=True,last=True,wait=8)
    return ok and tap(item,exact=True,last=True,wait=6)
def start(): sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(5)
def on(): return [l.split('.')[-1].strip() for l in sh(f"dumpsys package {P} | grep -A60 enabledComponents | grep launcher").split('\n') if l.strip()][:4]
def icons():
    if not front(): start()
    if find('App icon',exact=True) and find('Cookies',exact=True): return
    menu('Customize'); time.sleep(1.5)
    for _ in range(4):
        if find('looks for the whole app'): break
        sh('input swipe 540 1600 540 1000 300'); time.sleep(1.2)
    tap('App icon',exact=True,wait=6); time.sleep(1.5)
def choose(label):
    icons()
    for way in (-1,1):
        for _ in range(12):
            hit=[b for t,d,b in nodes() if d==label and b[1]>330 and b[3]<2250]
            if hit: b=hit[-1]; sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(2.5); say('CHOSE',label,'on:',on()); return True
            a,z=(1700,900) if way<0 else (900,1700); sh(f'input swipe 540 {a} 540 {z} 400'); time.sleep(1.2)
    say('NOT FOUND: icon',label); return False
def theme(which):
    menu('Customize'); time.sleep(1.5); tap(which,exact=True,wait=6); time.sleep(1.5); shot(which+'-customize'); back()
def home(name):
    page(HOST+'/article.html'); menu('New tab'); time.sleep(3); shot(name+'-home')
def look(label,mode):
    k=label.replace(' ','')
    if not choose(label): return
    shot(f'{k}-{mode}-icons'); back(2)
    home(f'{k}-{mode}')
    if k in ('Donut','Halloween','NewYear'): sh(f'dumpsys gfxinfo {P} reset'); time.sleep(6); say('AT REST',k,[l.strip() for l in sh(f'dumpsys gfxinfo {P}').split('\n') if 'frames' in l or 'percentile' in l][:8])
    menu('Settings'); time.sleep(1.5); shot(f'{k}-{mode}-settings'); back()
def part(f,*a):
    try:
        if not front(): start()
        f(*a)
    except SystemExit: restart(); start()
    except Exception: say('PART FAILED',a,traceback.format_exc()[-800:])
def web(name):
    page(HOST+'/article.html'); time.sleep(3); shot(name+'-page'); tap('Menu',exact=True,last=True); time.sleep(1); shot(name+'-menu'); back()
    page(HOST+'/dark.html'); time.sleep(3); shot(name+'-darkpage'); menu('Downloads'); time.sleep(1.5); shot(name+'-downloads'); back()
part(theme,'Light')
def plain(): home('Golden-light'); sh(f'dumpsys gfxinfo {P} reset'); time.sleep(6); say('AT REST Golden',[l.strip() for l in sh(f'dumpsys gfxinfo {P}').split('\n') if 'frames' in l or 'percentile' in l][:8])
part(plain)
for l in ('Strawberry','Donut','Ocean','Rainbow','Sunflower','Kitty','Eid','Ink'): part(look,l,'light')
part(web,'Ink-light'); part(choose,'Macaron'); part(web,'Macaron-light')
part(theme,'Dark')
for l in ('Halloween','Aurora','Emerald','Christmas','New Year','Neon','Forest'): part(look,l,'dark')
part(web,'Forest-dark')
part(choose,'Holi')
def black(): 
    back(2); menu('Customize'); time.sleep(1.5); tap('Night',exact=True,wait=6); time.sleep(2); shot('Holi-night-customize'); home('Holi-night'); menu('Settings'); time.sleep(1.5); shot('Holi-night-settings')
part(black)
def more():
    page(HOST+'/people.html'); time.sleep(3); hit=[b for t,d,b in nodes() if re.fullmatch(r'\d+',t) and b[1]>2050]
    if hit: b=hit[-1]; sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(2.5); shot('Holi-night-tabs'); back()
    menu('Grabber'); time.sleep(9); shot('Holi-night-grabber'); back(2); page(HOST+'/article.html'); menu('Bookmarks'); time.sleep(1.5); shot('Holi-night-bookmarks'); back()
part(more)
# A cold start in a look: the launch screen, the icon on the phone's own home screen.
def cold():
    page(HOST+'/article.html'); menu('Customize'); time.sleep(1.5); tap('Light',exact=True,wait=6,need=False); choose('Lotus'); time.sleep(6); sh('input keyevent 3'); time.sleep(3); shot('launcher')
    for go in 'ab':
        sh('input keyevent 3'); time.sleep(1); sh(f'am force-stop {P}'); time.sleep(2)
        r=subprocess.Popen(['adb','shell','screenrecord --time-limit 9 --size 540x1200 /sdcard/cold.mp4']); time.sleep(1.5)
        p=subprocess.Popen(['adb','shell',f'monkey -p {P} -c android.intent.category.LAUNCHER 1'])
        for i in range(12): say('window:',time.time()%100,[l.strip()[:160] for l in sh("dumpsys window windows | grep -E 'fl=.*SECURE'").split('\n') if l.strip()][:3])
        p.wait(); r.wait(); adb('pull','/sdcard/cold.mp4',f'{OUT}/cold-{go}.mp4'); subprocess.run(['ffmpeg','-loglevel','error','-i',f'{OUT}/cold-{go}.mp4','-vf','fps=5,scale=150:-1,tile=15x3','-frames:v','1',f'{OUT}/pictures/cold-{go}.jpg'])
    shot('cold-end'); say('ON AFTER START:',on()); sh('input keyevent 187'); time.sleep(2); shot('recents')
part(cold)
say('CRASHES:',[l for l in adb('logcat','-b','crash','-d').split('\n') if 'FATAL' in l or 'Exception' in l or 'Cmdline' in l][:20]); say(sh(f'dumpsys activity exit-info {P}')[:2000])
gone('at the end'); LC.terminate()
