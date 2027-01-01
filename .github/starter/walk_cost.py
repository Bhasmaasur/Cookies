# What the added lists cost someone who installs Cookies fresh: the same steps with the old and the new start.
from common import *
def mem():
    x=sh(f'dumpsys meminfo {P}'); g=lambda w:int((re.search(w+r':\s+(\d+)',x) or [0,0])[1])//1024
    return dict(total=g('TOTAL PSS'),java=g('Java Heap'),native=g('Native Heap'))
def launch():
    x=sh(f'am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n {P}/app.cookies.browser.launcher.Classic'); m=re.search(r'TotalTime: (\d+)',x); return int(m[1]) if m else x
def traces(since): return [l for l in adb('logcat','-d','-s','CkTrace:W').splitlines() if re.search(r'CkTrace\s*: ',l)][since:]
def said(l): return re.split(r'CkTrace\s*: ',l,maxsplit=1)[-1].strip()
def count(): return len(traces(0))
def wait(word,since,most):
    end=time.time()+most
    while time.time()<end:
        t=[said(l) for l in traces(since) if word in l]
        if t: return t
        time.sleep(3)
    return ['NOT SEEN: '+word]
say('processor',sh('cat /proc/cpuinfo | grep -m1 "model name"').strip())
import sys
for turn in (int(sys.argv[1]),):
    for app in (('old','new') if turn%2==0 else ('new','old')):
        install(app); n0=count(); say('==',turn,app,'first start ms',launch()); time.sleep(3)
        say('  engine, first start:',wait('engine ms',n0,40)); time.sleep(8); say('  memory after first start',mem())
        if turn==0: shot(app+'-first')
        u=wait('update done',n0,260); say('  ',u)
        if turn==0: say('\n'.join('     '+said(l) for l in traces(n0) if ' list ' in l))
        time.sleep(6); say('  engine, after the update:',[said(l) for l in traces(n0) if 'engine ms' in l][-1:]); say('  memory after the update',mem())
        for k in range(4):
            sh(f'am force-stop {P}'); time.sleep(3); n1=count(); t=launch(); e=wait('engine ms',n1,40); time.sleep(10); say('  again',k,'start ms',t,e,mem())
        page('http://10.0.2.2:8000/big.html',10)
        L=[]
        for k in range(6):
            r=evaluate("(()=>{const n=performance.getEntriesByType('navigation')[0];return JSON.stringify([Math.round(n.domContentLoadedEventEnd),Math.round(n.loadEventEnd),Math.round((performance.getEntriesByName('first-contentful-paint')[0]||{}).startTime||0)])})()"); L.append(r[0][1] if isinstance(r,list) and r else r)
            evaluate('setTimeout(()=>location.reload(),50)||1'); time.sleep(5)
        say('  big page [ready, loaded, first words] ms',L)
        say('  files on the phone MB',sh(f'du -sm /data/data/{P}/files/filters').strip())
say(adb('logcat','-b','crash','-d')[-3000:]); done()
