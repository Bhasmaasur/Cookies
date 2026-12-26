# Pictures of the account sheets: none yet, adding, and with accounts; in light, dark and Night, with glass off, large text and on a small phone.
import json
from phone import *
def start(): sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(7)
def back(n=1):
    for _ in range(n): sh('input keyevent 4'); time.sleep(1.2)
def mode(m):
    sh(f'am force-stop {P}'); f=f'/data/data/{P}/shared_prefs/cookies_settings.xml'
    sh(f"sed -i -E 's/(name=\"theme_mode\">)[A-Z]+/\\1{m}/' {f}"); say(m,sh(f'grep theme_mode {f}').strip()); start()
def accounts(on):
    sh(f'am force-stop {P}'); d=f'/data/data/{P}/files'; f=d+'/accounts.json'
    if not on: sh(f'rm -f {f}'); return
    one=lambda i,p,e,n,s,c:{'id':i,'provider':p,'email':e,'name':n,'signedIn':s,'color':c,'addedAt':1,'signedInAt':1,'webmail':''}
    open('a.json','w').write(json.dumps({'v':1,'main':'a','declined':[],'accounts':[one('a','GOOGLE','sam.lee@gmail.com','Sam Lee',True,1),one('b','PROTON','sam@proton.me','',True,3),one('c','OTHER','sam@work.example','Work',False,5)]}))
    adb('push','a.json','/data/local/tmp/a.json'); own=sh(f'stat -c %U:%G {d}').strip()
    sh(f'cp /data/local/tmp/a.json {f}; chown {own} {f}; chmod 600 {f}; restorecon {f}')
def sheet(name):
    tap('Accounts',exact=True,wait=10); time.sleep(1.8); shot(name)
say(adb('root')); time.sleep(4); adb('wait-for-device')
tap('Menu',exact=True,last=True); tap('Customize',exact=True,last=True); time.sleep(1.5); tap('Light',exact=True,wait=8); time.sleep(1); back(2)
for m in ('LIGHT','DARK','NIGHT'):
    accounts(False); mode(m); sheet(m+'-none')
    tap('Google',exact=True); time.sleep(1.8); shot(m+'-google')
    if m=='LIGHT':
        tap('Email',exact=True,last=True); sh('input text sam@gm'); time.sleep(1.5); shot('LIGHT-google-typing'); back(1)
    tap('Back',exact=True); time.sleep(1.5); tap('Other',exact=True); time.sleep(1.8); shot(m+'-other'); back(1)
    accounts(True); start(); sheet(m+'-three'); tap('Add an account',exact=True); time.sleep(1.8); shot(m+'-plus'); tap('Back',exact=True); time.sleep(1.5)
    tap('Sam Lee',exact=True); time.sleep(1.8); shot(m+'-sam')
    if m=='LIGHT': tap('Edit name and address',exact=True); time.sleep(1.8); shot('LIGHT-edit'); back(1)
# Large text, and a small phone.
accounts(False); sh('settings put system font_scale 1.5'); mode('LIGHT'); sheet('large-none'); tap('Google',exact=True); time.sleep(1.5); shot('large-google'); accounts(True); start(); sheet('large-three')
sh('settings put system font_scale 1.0'); sh('wm size 720x1280'); sh('wm density 320'); accounts(False); start(); sheet('small-none'); accounts(True); start(); sheet('small-three'); sh('wm size reset; wm density reset')
gone('at the end'); LC.terminate()
