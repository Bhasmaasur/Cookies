import subprocess,time,re,os,sys,xml.etree.ElementTree as E
os.makedirs('out/pictures',exist_ok=True); log=open('out/walk.txt','w'); P=sys.argv[1]; n=0
def say(*a): s=' '.join(map(str,a)); print(s,flush=True); log.write(s+'\n'); log.flush()
def adb(*a,t=90):
    try: return subprocess.run(['adb',*a],capture_output=True,timeout=t).stdout.decode('utf8','replace')
    except subprocess.TimeoutExpired: return ''
def sh(c,t=90): return adb('shell',c,t=t)
LC=subprocess.Popen(['adb','logcat','-v','threadtime'],stdout=open('out/logcat.txt','w'))
def shot(name):
    global n; n+=1
    open(f'out/pictures/{n:02d}-{name}.png','wb').write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True,timeout=60).stdout)
def nodes():
    for _ in range(5):
        sh('rm -f /sdcard/w.xml; uiautomator dump /sdcard/w.xml'); x=adb('exec-out','cat','/sdcard/w.xml')
        if x.startswith('<?xml'): return [(e.get('text') or '',e.get('content-desc') or '',list(map(int,re.findall(r'-?\d+',e.get('bounds'))))) for e in E.fromstring(x).iter('node') if e.get('text') or e.get('content-desc')]
        time.sleep(1)
    return []
def texts(): return [t or '['+d+']' for t,d,_ in nodes()]
def find(w,exact=False,last=False):
    hit=[b for t,d,b in nodes() if ((w in (t,d)) if exact else (w.lower() in (t+' '+d).lower()))]
    return (hit[-1] if last else hit[0]) if hit else None
def mid(b): return (b[0]+b[2])//2,(b[1]+b[3])//2
def tap(w,exact=False,last=False):
    b=find(w,exact,last)
    if b: x,y=mid(b); sh(f'input tap {x} {y}'); say('tapped',w,b); time.sleep(1.5)
    else: say('NOT FOUND',w,texts()[:40])
    return bool(b)
def start(): sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(8)
def pid(): return sh(f'pidof {P}').strip()
def tabs():
    """To the tab view: the square with the number, in the bar."""
    b=[b for t,d,b in nodes() if re.fullmatch(r'\d+',t) and b[3]-b[1]<160]; x,y=mid(b[-1]); sh(f'input tap {x} {y}'); time.sleep(2.5)
def cards(): return [mid(b) for t,d,b in nodes() if d=='Close tab']
def film(name,what):
    r=subprocess.Popen(['adb','shell',f'screenrecord --time-limit 60 --bit-rate 12000000 /sdcard/f.mp4']); time.sleep(1.5)
    what(); time.sleep(1); sh('pkill -INT screenrecord'); r.wait(timeout=30); time.sleep(1); adb('pull','/sdcard/f.mp4',f'out/{name}.mp4')
# A finger: every call sends one event. The first steps are small, as a finger's are, or the card takes them for a swipe.
def m(k,x,y): sh(f'input motionevent {k} {int(x)} {int(y)}')
def steps(x,y,X,Y,k): 
    c=[(x+(X-x)*a,y+(Y-y)*a) for a in [i/k for i in range(1,k+1)]]
    for d in (4,9,15): c.insert({4:0,9:1,15:2}[d],(x+d*(1 if X>=x else -1)*(X!=x),y+d*(1 if Y>=y else -1)*(Y!=y)))
    sh('; '.join(f'input motionevent MOVE {int(a)} {int(b)}' for a,b in c))
def hold(x,y,name=None):
    m('DOWN',x,y); time.sleep(1.2)
    if name: shot(name)
def inside(c): return c[0]-170,c[1]+330      # from a card's X to the middle of its page
def calm():
    for _ in range(12):
        b=find('Wait',True)
        if not b: return
        x,y=mid(b); sh(f'input tap {x} {y}'); say("the test phone's own screen parts were slow: waiting"); time.sleep(6)
time.sleep(20); calm(); sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS'); start(); calm()
for w in ('Skip','Not now','Later','Continue','Start','Done'):
    if find(w,True): tap(w,True)
first=pid(); say(texts()[:20])
def look(theme):
    tap('Menu',True); tap('Settings',True); tap('Customize'); time.sleep(1.5); tap(theme,True); time.sleep(1.5); shot('customize-'+theme)
    for _ in range(4):
        if find('Search or enter address') and find('Menu',True): break
        sh('input keyevent BACK'); time.sleep(1.2)
def one(theme):
    """As in the recording: one tab, held, then dragged about."""
    tabs(); shot(theme+'-one-tab'); x,y=inside(cards()[0]); say('card',x,y)
    def go():
        hold(x,y,theme+'-held'); steps(x,y,x+180,y+700,12); time.sleep(.6); shot(theme+'-dragged')
        steps(x+180,y+700,x+430,y+300,8); time.sleep(.5); shot(theme+'-dragged-on'); m('UP',x+430,y+300); time.sleep(1)
    film(theme+'-one-tab',go); shot(theme+'-let-go')
    sh('input keyevent BACK'); time.sleep(1.5)
look('Light'); one('light'); look('Night'); one('night'); look('Dark'); one('dark'); look('Light')
# More tabs: two pages and a private one.
for u in ('https://example.com/','https://www.iana.org/help/example-domains','https://www.iana.org/domains'):
    sh(f"am start -a android.intent.action.VIEW -d '{u}' -p {P}"); time.sleep(9)
tap('Menu',True); tap('New private tab'); time.sleep(3); shot('private-page'); say(texts()[:12])
# With a private tab in front Android takes no pictures of the app: back to the first tab.
tabs(); x,y=inside(cards()[0]); sh(f'input tap {x} {y}'); time.sleep(3)
def many_tabs(): tabs(); time.sleep(1); return cards()
C=many_tabs(); shot('four-tabs'); say('cards',C,texts())
def many(theme):
    C=cards(); x,y=inside(C[-1])
    def go():
        hold(x,y,theme+'-private-held'); steps(x,y,x-30,y+560,8); time.sleep(.6); shot(theme+'-private-dragged')
        m('UP',x-30,y+560); time.sleep(1)
    film(theme+'-private',go); shot(theme+'-private-let-go')
many('light')
def order(): return [t for t,d,b in nodes() if t and b[1]>200 and b[3]<2150 and not t.isdigit()]
# The second over the edge of the first: it moves there.
say('before moving',order()); C=cards(); x,y=inside(C[1]); X,Y=inside(C[0])
def go(): hold(x,y); steps(x,y,X-195,Y,5); time.sleep(.8); shot('light-moved-over-the-edge'); m('UP',X-195,Y); time.sleep(1)
go(); shot('light-moved'); say('after moving',order())
# The third onto the middle of the first: a group.
say('cards',cards()); C=cards(); x,y=inside(C[2]); X,Y=inside(C[0])
def go(): hold(x,y); steps(x,y,X,Y+50,3); time.sleep(1.2); shot('light-over-another'); m('UP',X,Y+50); time.sleep(1.5)
go(); shot('light-grouped'); say('grouped',order())
g=find('Group',last=False); say('group at',g,[x for x in nodes() if 'roup' in x[0]+x[1]])
# The group's own card, pressed.
C=cards(); x,y=inside(C[0]); m('DOWN',x,y); time.sleep(.25); shot('light-group-card-pressed'); m('CANCEL',x,y); time.sleep(1)
if find('Rename'): shot('group-menu'); sh('input keyevent BACK'); time.sleep(1)
sh(f'input tap {x} {y}'); time.sleep(2.5); shot('light-in-the-group'); say('in the group',order())
C=cards()
if C:
    x,y=inside(C[0])
    def go(): hold(x,y,'light-in-group-held'); steps(x,y,x+100,y+700,10); time.sleep(.6); shot('light-in-group-dragged'); m('UP',x+100,y+700); time.sleep(1)
    go(); shot('light-in-group-let-go')
sh('input keyevent BACK'); time.sleep(1.5)
# A long press without moving: the tab's options, as before.
C=cards(); say('cards',C); x,y=inside(C[-1]); hold(x,y); m('UP',x,y); time.sleep(1.5); shot('options'); say('options',texts()[:14]); sh('input keyevent BACK'); time.sleep(1.5)
# Swiped away: closed.
C=cards(); x,y=inside(C[-1]); before=len(C); sh(f'input swipe {x+60} {y} {x-330} {y} 220'); time.sleep(1.5); shot('swiped-away'); say('cards before and after the swipe',before,len(cards()))
# Dark, with what's left.
sh('input keyevent BACK'); time.sleep(1.5)
for theme in ('Night','Dark'):
    look(theme); tabs(); C=cards(); x,y=inside(C[-1])
    hold(x,y,theme.lower()+'-several-held'); steps(x,y,x-20,y+700,10); time.sleep(.6); shot(theme.lower()+'-several-dragged'); m('UP',x-20,y+700); time.sleep(1); sh('input keyevent BACK'); time.sleep(1.5)
# A tap opens it, on its page and on its name.
tabs(); C=cards(); x,y=C[0]; sh(f'input tap {x-170} {y+330}'); time.sleep(2); say('opened' if not find('Search your tabs') else 'NOT OPENED'); shot('opened')
say('same app all along:',first==pid(),first,pid()); say(adb('logcat','-b','crash','-d')[-3000:])
LC.terminate()
