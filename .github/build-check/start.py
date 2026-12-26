# Films cold starts, before (2.1.0) and after, and says how long the window was black, light or something else.
import subprocess
S='"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign --ks t.p12 --ks-pass pass:throwaway --out '
subprocess.run('curl -fsSL -o old.apk https://github.com/Bhasmaasur/Cookies/releases/download/v2.1.0/Cookies-2.1.0.apk && mv signed.apk new.apk && '+S+'signed.apk old.apk',shell=True,check=True)
from phone import *
def rest():
    for i in range(20):
        if float(sh('cat /proc/loadavg').split()[0] or 9)<2.0: return
        time.sleep(6)
def scale(v):
    for k in ('window_animation_scale','transition_animation_scale','animator_duration_scale'): sh(f'settings put global {k} {v}')
def kind(px):
    r,g,b=px; return 'BLACK' if max(px)<=4 else 'dark' if max(px)<70 else 'light' if min(px)>=205 else 'other'
def timeline(name):
    # 20 pictures a second; the middle of the screen, above the search field and below the clock.
    raw=subprocess.run(['ffmpeg','-loglevel','error','-i',f'{OUT}/{name}.mp4','-vf','fps=20,scale=54:120','-f','rawvideo','-pix_fmt','rgb24','-'],capture_output=True).stdout
    size=54*120*3; runs=[]
    for i in range(len(raw)//size):
        f=raw[i*size:(i+1)*size]; at=[(6,20),(48,20),(6,96),(48,96),(27,100)]
        px=[tuple(f[(y*54+x)*3:(y*54+x)*3+3]) for x,y in at]; k=[kind(p) for p in px]; k=max(set(k),key=k.count)
        mid=px[0]
        if runs and runs[-1][0]==k: runs[-1][1]+=1
        else: runs.append([k,1,'#%02X%02X%02X'%mid])
    say(name,' > '.join(f'{k} {n/20:.2f}s {c}' for k,n,c in runs))
def film(name,who=None,quick=False):
    who=who or P
    sh('input keyevent 3'); time.sleep(1); sh(f'am force-stop {who}'); rest()
    r=subprocess.Popen(['adb','shell','screenrecord --time-limit 9 --size 540x1200 /sdcard/cold.mp4']); time.sleep(1.5)
    sh(f'monkey -p {who} -c android.intent.category.LAUNCHER 1'); r.wait(); adb('pull','/sdcard/cold.mp4',f'{OUT}/{name}.mp4')
    subprocess.run(['ffmpeg','-loglevel','error','-y','-i',f'{OUT}/{name}.mp4','-vf','fps=10,scale=110:-1,tile=20x5','-frames:v','1',f'{OUT}/pictures/{name}.jpg'])
    timeline(name); say('  shown after',re.findall(r'Displayed [^\n]*browser[^\n]*',adb('logcat','-d','-t','3000','-s','ActivityTaskManager'))[-1:])
def stored():
    time.sleep(12); x=sh('abx2xml /data/system/users/0/package-restrictions.xml - 2>/dev/null || cat /data/system/users/0/package-restrictions.xml')
    say('  stored launch screen:',re.findall(r'<pkg name="'+re.escape(P)+r'"[^>]*?splash-screen-theme="([^"]*)"',x) or 'none')
def choose(what):
    if not front(): sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(8)
    tap('Menu',exact=True,last=True); tap('Customize',exact=True,last=True); time.sleep(1.5); tap(what,exact=True,wait=8); time.sleep(1.5); sh('input keyevent 4'); time.sleep(1)
def icon(what):
    tap('Menu',exact=True,last=True); tap('Customize',exact=True,last=True); time.sleep(1.5)
    for _ in range(4):
        if find('looks for the whole app'): break
        sh('input swipe 540 1600 540 1000 300'); time.sleep(1.2)
    tap('App icon',exact=True,wait=6); time.sleep(1.5)
    for way in (1,-1):
        for _ in range(12):
            hit=[b for t,d,b in nodes() if d==what and b[1]>330 and b[3]<2250]
            if hit: b=hit[-1]; sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); say('chose',what); time.sleep(8); return
            a,z=(1700,900) if way>0 else (900,1700); sh(f'input swipe 540 {a} 540 {z} 400'); time.sleep(1.2)
    say('NOT FOUND: icon',what)
def left_on(mode):
    # The theme changed without the launch screen hearing of it: what 2.1.0 can leave behind.
    sh(f'am force-stop {P}'); f=f'/data/data/{P}/shared_prefs/cookies_settings.xml'
    sh(f"sed -i 's/>NIGHT</>{mode}</' {f}"); say('  settings:',sh(f"grep -i theme_mode {f}").strip())
say('root:',adb('root')); time.sleep(4); adb('wait-for-device'); say(sh('id'))
choose('Light'); icon('Sunflower'); stored(); film('old-light-a'); film('old-light-b')
choose('Night'); stored(); left_on('LIGHT'); film('old-stale-a'); film('old-stale-b'); stored()
say('update:',adb('install','-r','new.apk',t=300).strip()); film('new-stale-first'); stored(); film('new-stale-second')
scale(1); film('new-light-moving'); scale(0)
sh('cmd uimode night yes'); time.sleep(2); film('new-light-on-dark-phone'); sh('cmd uimode night no')
choose('Dark'); stored(); film('new-dark')
choose('Night'); stored(); film('new-night')
left_on('LIGHT'); film('new-forced-a'); stored(); film('new-forced-b')
choose('System'); stored(); film('new-system-light'); sh('cmd uimode night yes'); time.sleep(2); film('new-system-dark'); sh('cmd uimode night no')
film('clock-app','com.google.android.deskclock')
gone('at the end')
