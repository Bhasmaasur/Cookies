from phone import *
import subprocess, time, re, os, sys
LC=__import__('phone').LC
# ---- the address bar keeps quiet about the past
page(HOST+'/live.html'); page(HOST+'/people.html'); time.sleep(6)
tap('10.0.2.2',wait=6); time.sleep(3); shot('search-on-page'); say('SEARCH ON A PAGE:',texts()[:30])
sh('input keyevent 4'); time.sleep(1); sh('input keyevent 4'); time.sleep(1.5)
tap('Menu',exact=True,last=True); tap('New tab',exact=True,last=True,wait=6); time.sleep(2); tap('Search or enter address',wait=6); time.sleep(3); shot('search-empty'); say('SEARCH, NOTHING TYPED:',texts())
sh("input text 'people'"); time.sleep(5); shot('search-typed'); say('SEARCH, TYPED:',texts()[:30])
sh('input keyevent 4'); time.sleep(1); sh('input keyevent 4'); time.sleep(1)
# ---- duplicates, best, filters
page(HOST+'/people.html'); time.sleep(5)
tap('Menu',exact=True,last=True); tap('Grabber',exact=True,last=True); time.sleep(12); shot('people'); say('PEOPLE:',[t for t in texts() if 'found' in t or t in('2','3')])
tap('Select best',last=True); time.sleep(1.5); shot('people-best'); say('BEST:',[t for t in texts() if 'selected' in t or t.startswith('Best')])
tap('More',exact=True,last=True); time.sleep(1); say('MORE:',[t for t in texts() if 'selected' in t]); tap('Clear',exact=True,last=True); time.sleep(1)
tap('3',exact=True,last=True,wait=5); time.sleep(2); shot('versions'); say('VERSIONS:',texts()[-22:])
tap('Download 1000 × 1500',last=True,wait=5); finished(1,60)
tap('Filter and sort',exact=True,last=True); time.sleep(2); shot('filter'); say('FILTER:',texts()[-60:])
sh('input swipe 540 1700 540 600 300'); time.sleep(1.5); shot('filter-2'); sh('input swipe 540 1700 540 600 300'); time.sleep(1.5); shot('filter-3')
sh('input keyevent 4'); time.sleep(1.5); sh('input keyevent 4'); time.sleep(1.5)
# ---- icons in their folder
page(HOST+'/live.html'); tap('Menu',exact=True,last=True); tap('Customize',exact=True,last=True); time.sleep(2)
sh('input swipe 540 1900 540 900 300'); time.sleep(1.5); shot('customize'); tap('App icon',last=True,wait=6); time.sleep(2); shot('icons'); say('ICONS:',texts()[-34:])
sh('input keyevent 4'); time.sleep(1); sh('input keyevent 4'); time.sleep(1)
# ---- always protected
def secure(): return ' SECURE' in ' '.join(l for l in sh("dumpsys window windows | grep -A25 'Window{.*%s'"%P).split('\n') if 'fl=' in l)
page(HOST+'/live.html'); say('SECRET ON AN ORDINARY PAGE:',secure()); tap('Menu',exact=True,last=True); tap('Settings',exact=True,last=True); time.sleep(2)
tap('Security',exact=True,wait=5,need=False) or (sh('input swipe 540 1900 540 900 300'),time.sleep(1.5),tap('Security',exact=True,wait=6)); time.sleep(2); shot('security'); say('SECURITY:',texts())
sh('input keyevent 4'); time.sleep(1); sh('input keyevent 4'); time.sleep(1)
page('https://www.paypal.com/'); time.sleep(6); say('SECRET AT PAYPAL:',secure()); 
tap('Shields up',wait=5,need=False); time.sleep(2); say('SHIELD THERE:',texts()[-20:]); sh('input keyevent 4'); time.sleep(1)
# ---- what worked before still does
page(HOST+'/page.html'); time.sleep(5); tap('Menu',exact=True,last=True); tap('Grabber',exact=True,last=True); time.sleep(9); shot('page')
grab('1080p.mp4','720p'); grab('report.pdf','DOCX')
say(files())
adb('pull','/sdcard/Download','pulled',t=300)
for d,_,fs in os.walk('pulled'):
    for f in fs:
        p=os.path.join(d,f)
        r=subprocess.run(['ffprobe','-v','error','-show_entries','stream=codec_type,codec_name,width,height:format=duration,size','-of','compact',p],capture_output=True,text=True)
        say('FILE',f,os.path.getsize(p),r.stdout.replace('\n',' '),r.stderr[:200])
say('CRASHES:',[l for l in adb('logcat','-b','crash','-d').split('\n') if 'FATAL' in l or 'CANNOT LINK' in l or 'Cmdline' in l]); say(sh(f'dumpsys activity exit-info {P}')[:4000])
gone('before the searches')
say('---- searches')
# ---- a real picture search
up=alive_now
def bar_menu():
    for _ in range(3):
        hit=[b for t,d,b in nodes() if d=='Menu' and b[3]>b[1]]
        if hit: b=hit[0]; sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(1.5); return True
        sh('input swipe 540 900 540 1500 250'); time.sleep(1.5)
    return False
def search(name,u):
    page(u); time.sleep(8)
    if not up(): return False
    sh('input swipe 540 1700 540 1100 300'); time.sleep(2); shot(name+'-page')
    if not bar_menu(): say(name,'no menu',texts()[:12]); return up()
    tap('Grabber',exact=True,last=True)
    for i in range(4):
        time.sleep(6)
        if not up(): return False
        say(name.upper(),i,[t for t in texts() if 'found' in t or 'ompar' in t or t in('Full size','2','3','4')][:30])
    shot(name); tap('Select best',last=True,wait=4,need=False); time.sleep(1); say('  BEST:',[t for t in texts() if 'selected' in t]); shot(name+'-best'); tap('Clear',exact=True,last=True,wait=3,need=False); time.sleep(1)
    first=[b for t,d,b in nodes() if b[1]>620 and b[2]-b[0]>250 and b[3]-b[1]>250][:1]
    b=find('Full size',exact=True) or find('2',exact=True) or (first[0] if first else None)
    if b:
        sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(8)
        if not up(): return False
        shot(name+'-versions'); say('  VERSIONS:',texts()[-18:]); c=count(); tap('Download ',last=True,wait=4,need=False); finished(c+1,60); sh('sync'); time.sleep(3)
    gone(name); sh('input keyevent 4'); time.sleep(1.5); return up()
sites=(('duck','https://duckduckgo.com/?q=saree&iax=images&ia=images'),('brave','https://search.brave.com/images?q=saree'),('bing','https://www.bing.com/images/search?q=saree'))
for name,u in sites:
    for attempt in (1,2):
        try: ok=search(name,u)
        except SystemExit: ok=False
        if ok: break
        restart()
adb('pull','/sdcard/Download','pulled2',t=300)
for d,_,fs in os.walk('pulled2'):
    for f in fs: say('FILE',f,os.path.getsize(os.path.join(d,f)),subprocess.run(['ffprobe','-v','error','-show_entries','stream=codec_name,width,height','-of','compact',os.path.join(d,f)],capture_output=True,text=True).stdout.replace('\n',' '))
gone('at the end'); LC.terminate()
