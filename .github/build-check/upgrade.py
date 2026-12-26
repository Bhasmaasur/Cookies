# What a person with 1.30.0 gets: the old app with a page, a bookmark and a changed setting, then the new one over it.
import subprocess
S='"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign --ks t.p12 --ks-pass pass:throwaway --out '
subprocess.run('curl -fsSL -o old.apk https://github.com/Bhasmaasur/Cookies/releases/download/v1.30.0/Cookies-1.30.0.apk && mv signed.apk new.apk && '+S+'signed.apk old.apk',shell=True,check=True)
from phone import *   # installs signed.apk, now the old one, and starts it
def back(n=1):
    for _ in range(n): sh('input keyevent 4'); time.sleep(1.2)
page(HOST+'/article.html'); time.sleep(3); shot('old-page')
tap('Bookmark',exact=True,wait=6,need=False) or tap('Bookmark',wait=4); time.sleep(1); shot('old-bookmarked')
tap('Menu',exact=True,last=True); tap('Customize',exact=True,last=True); time.sleep(1.5); tap('Light',exact=True,wait=6); time.sleep(1); shot('old-customize'); back(2)
say(sh('dumpsys activity recents | head -5'))
say('update:',adb('install','-r','new.apk',t=300).strip()); say(sh(f"dumpsys package {P} | grep versionName"))
for i in range(20):   # a phone at rest, not one that's still starting up itself
    load=float(sh('cat /proc/loadavg').split()[0] or 9)
    if load<2.5: break
    time.sleep(8)
say('LOAD BEFORE THE FIRST START:',load)
sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(3); shot('new-starting'); time.sleep(8); shot('new-start'); tap('Wait',exact=True,wait=1,need=False) and say('IT WAS SLOW TO START'); say('AFTER THE UPDATE:',texts()[:40])
page(HOST+'/article.html'); time.sleep(3); shot('new-page'); tap('Menu',exact=True,last=True); time.sleep(1); shot('new-menu'); tap('Bookmarks',exact=True,last=True); time.sleep(1.5); shot('new-bookmarks'); say('BOOKMARKS:',texts())
back(); tap('Menu',exact=True,last=True); tap('Customize',exact=True,last=True); time.sleep(1.5); shot('new-customize'); say('CUSTOMIZE:',texts()[:30]); back(1)
sh('input keyevent 3'); time.sleep(2); sh('input swipe 540 2100 540 700 300'); time.sleep(2.5); shot('app-drawer')
say('ENTRIES:',sh(f"cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER {P} | tail -5"))
say('CRASHES:',[l for l in adb('logcat','-b','crash','-d').split('\n') if 'FATAL' in l or 'Exception' in l or 'Cmdline' in l][:20]); say(sh(f'dumpsys activity exit-info {P}')[:1500])
gone('at the end'); LC.terminate()
