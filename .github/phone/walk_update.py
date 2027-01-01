# An app that unpacked Python with the library, updated to one that does it by itself.
from safe import *
import subprocess,glob
B=f'{D}/no_backup/youtubedl-android'
def link(u,name='A test film'):
    menu('Download from a link'); time.sleep(3); tap('Link',True) or tap('Paste or type a link'); time.sleep(1); sh(f"input text '{u}'"); time.sleep(1); sh('input keyevent 66')
    for _ in range(30):
        time.sleep(2); T=texts()
        if any(name in t for t in T) or any('could' in t.lower() for t in T): break
    for _ in range(4):
        if find('Start Downloading'): break
        sh('input swipe 360 1000 360 420 400'); time.sleep(1.5)
    shot('sheet'); say(T[:16]); ok=tap('Start Downloading'); time.sleep(1); return ok
def state(w): say(w,sh(f'ls -la {B} {B}/packages; cat {B}/packages/python.txt; echo; du -sh {B}/packages/python; find {B}/packages/python -type l | wc -l; find {B}/packages/python -type f | wc -l'))
fresh(); m=mark(); say('link read:',link(H+'/m/film.html')); say('saved:',wait_for(1,'A test film')); state('== before the update')
say('the update:',adb('install','--no-incremental','-r','after.apk',t=200)); start(); calm()
t=time.time(); say('link read:',link(H+'/m/film.html')); say('seconds until asked to save:',round(time.time()-t)); say('saved again:',wait_for(2,'A test film')); state('== after the update'); shot('after')
sh(f'am force-stop {P}'); start(); calm(); t=time.time(); say('link read again:',link(H+'/m/film.html')); say('seconds:',round(time.time()-t)); say('saved a third time:',wait_for(3,'A test film')); shot('third')
say(sh('ls -la /sdcard/Download/Cookies')); say('\n'.join(l for l in adb('logcat','-d').splitlines() if 'CookiesSite' in l)[-2000:] or 'no trouble'); say(adb('logcat','-b','crash','-d')[-3000:] or 'no crash'); done()
