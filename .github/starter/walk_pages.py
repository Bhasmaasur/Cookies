# How fast pages open with the lists of the earlier start, of the new one, and of the new one without one big list.
from common import *
import sys,statistics as st,urllib.request,websocket
TOP_='chat newsletter social ar bg zh cs nl et fi fr de el he hu in id it ja ko lv lt mk nordic fa pl ro ru sl es sv th tr vi'.split()
V={'earlier':'','new':','.join(t+'|1' for t in TOP_),'new without id':','.join(t+('|0' if t=='id' else '|1') for t in TOP_)}
F=f'/data/data/{P}/shared_prefs/cookies_settings.xml'
def said(word): return [re.split(r'CkTrace\s*: ',l,maxsplit=1)[-1].strip() for l in adb('logcat','-d','-s','CkTrace:W').splitlines() if re.search(r'CkTrace\s*: ',l) and word in l]
def choose(v):
    sh(f'am force-stop {P}'); time.sleep(1); x=re.sub(r'\s*<string name="filter_topics">[^<]*</string>|\s*<string name="filter_topics" ?/>','',adb('exec-out','cat',F))
    open('p.xml','w').write(x.replace('</map>',f'<string name="filter_topics">{v}</string></map>')); adb('push','p.xml','/data/local/tmp/p.xml'); sh(f'cat /data/local/tmp/p.xml > {F}')
class Page:
    def __init__(s):
        m=re.findall(r'@(webview_devtools_remote_\d+)',sh('cat /proc/net/unix'))[0]; adb('forward','tcp:9222','localabstract:'+m)
        L=[p for p in json.load(urllib.request.urlopen('http://127.0.0.1:9222/json',timeout=10)) if p.get('type')=='page' and ':8000' in p['url']]
        s.w=websocket.create_connection(L[0]['webSocketDebuggerUrl'],timeout=30,suppress_origin=True); s.n=0
    def ask(s,m,**p):
        s.n+=1; s.w.send(json.dumps({'id':s.n,'method':m,'params':p}))
        while True:
            r=json.loads(s.w.recv())
            if r.get('id')==s.n: return r.get('result',{})
GET="(()=>{const n=performance.getEntriesByType('navigation')[0],c=[...document.adoptedStyleSheets].reduce((a,s)=>a+s.cssRules.length,0);return JSON.stringify([Math.round(n.domContentLoadedEventEnd),Math.round(n.loadEventEnd),Math.round((performance.getEntriesByName('first-contentful-paint')[0]||{}).startTime||0),c])})()"
install('new'); start(); calm(); end=time.time()+280
while time.time()<end and not said('update done'): time.sleep(5)
say(said('update done')); time.sleep(8); names=list(V); k=int(sys.argv[1]); names=names[k:]+names[:k]
for round_ in range(2):
    for name in names:
        n0=len(said('engine ms')); choose(V[name]); start(); e=time.time()+30
        while time.time()<e and len(said('engine ms'))<=n0: time.sleep(2)
        say('==',name,said('engine ms')[-1]); page('http://10.0.2.2:8000/pics.html',8); p=Page()
        for slow in (1,5):
            p.ask('Emulation.setCPUThrottlingRate',rate=slow); R=[]
            for _ in range(11):
                p.ask('Page.reload'); time.sleep(1.2+slow*.45); v=p.ask('Runtime.evaluate',expression=GET,returnByValue=True).get('result',{}).get('value'); R.append(json.loads(v) if v else None)
            R=[r for r in R[1:] if r]; say(f'  {name} | slowed {slow}x | middle value of {len(R)}: ready',st.median(r[0] for r in R),'loaded',st.median(r[1] for r in R),'first words',st.median(r[2] for r in R),'rules on the page',R[-1][3],'| ready each',[r[0] for r in R])
        p.w.close()
done()
