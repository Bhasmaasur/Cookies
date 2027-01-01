# Someone installs the new version and never had Cookies.
from common import *
def look(name,mode):
    sh(f'cmd uimode night {mode}'); time.sleep(3); start(); calm(); say(name,'| phone',('dark' if mode=='yes' else 'light'),'| brightness',brightness()); shot(f'{name}-{mode}')
sh('cmd uimode night no'); install('new'); start(); calm(); shot('first-light'); say('first start, light phone, brightness',brightness(),texts()[:20]); say(kept())
look('home','yes'); look('home','no'); sh(f'am force-stop {P}'); look('again','no'); say('again',kept())
if tap('Search or enter address',True): time.sleep(2); sh("input text 'cats'"); time.sleep(3); say('icons above the keyboard:',[t for t in texts() if 'Search once' in t or 'search icons' in t]); shot('row'); sh('input keyevent 4'); time.sleep(1); sh('input keyevent 4'); time.sleep(1)
def settings(*way):
    sh(f'am force-stop {P}'); start(); calm()
    for w in ('Menu','Settings')+way:
        if not tap(w,True,8):
            sh('input swipe 360 1200 360 500 300'); time.sleep(1); tap(w,True,6)
        time.sleep(2)
settings('Customize'); shot('customize'); settings('Search'); shot('search'); say(texts()[:25])
settings('Accounts & passwords'); shot('accounts'); say(texts()[:25])
settings('Shields'); shot('shields'); say(texts()[:30])
settings('Shields','Ad & tracker blocking'); shot('ads'); say(texts()[:30])
for k in range(5): sh('input swipe 360 1300 360 400 400'); time.sleep(1.5); shot(f'ads-{k}')
settings('Shields','Hide distractions'); shot('distractions'); settings('Shields','Pop-up & banner blocking'); shot('boxes')
page('https://example.com/',10); say('sites can ask for a passkey:',evaluate('typeof PublicKeyCredential'))
say(evaluate("(window.k='waiting',navigator.credentials.get({publicKey:{challenge:new Uint8Array(32),timeout:20000}}).then(()=>k='given',e=>k=e.name+': '+e.message),k)")); time.sleep(4); shot('passkey'); say('asked for one with no password manager on the phone:',evaluate('window.k'),texts()[:12]); time.sleep(6); say(evaluate('window.k'))
for name,u in (('github','https://github.com/login'),('google','https://accounts.google.com/')): page(u,12); shot('sign-in-'+name); say(name,evaluate('document.title+" "+typeof PublicKeyCredential'),pid())
for name,u in (('wikipedia','https://en.wikipedia.org/wiki/Cookie'),('bbc','https://www.bbc.com/news'),('spiegel','https://www.spiegel.de/')): page(u,14); shot(name); say(name,evaluate('document.title'),pid())
say(adb('logcat','-b','crash','-d')[-3000:]); done()
