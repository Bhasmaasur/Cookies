# The bin in History, as it looks in light and dark, with a history of ordinary sites.
import sys
from common import *
D=f'/data/data/{P}'
SITES=(('https://en.wikipedia.org/wiki/Taj_Mahal','Taj Mahal - Wikipedia',4),('https://www.bbc.com/weather','BBC Weather',16),('https://www.nasa.gov/','NASA',33),('https://developer.mozilla.org/','MDN Web Docs',61),('https://www.gutenberg.org/','Free eBooks | Project Gutenberg',95),('https://archive.org/','Internet Archive',160),('https://www.openstreetmap.org/','OpenStreetMap',1500),('https://en.wikipedia.org/wiki/Banyan','Banyan - Wikipedia',1560))
fresh(); home=texts(); say(home[:12]); page('https://example.com/',8); sh('input keyevent HOME'); time.sleep(3); sh(f'am force-stop {P}')
def put(theme):
    t=int(time.time()*1000); L=[{'u':u,'t':n,'v':2,'l':t-m*60000} for u,n,m in SITES]; open('/tmp/h.json','w').write(json.dumps(L)); adb('push','/tmp/h.json','/data/local/tmp/h.json')
    x=sh(f'cat {D}/shared_prefs/cookies_settings.xml'); x=re.sub(r'\s*<string name="theme_mode">[^<]*</string>','',x).replace('</map>',f'    <string name="theme_mode">{theme}</string>\n</map>'); open('/tmp/s.xml','w').write(x); adb('push','/tmp/s.xml','/data/local/tmp/s.xml')
    sh(f'cat /data/local/tmp/h.json > {D}/files/history.json; cat /data/local/tmp/s.xml > {D}/shared_prefs/cookies_settings.xml; U=$(stat -c %u {D}); chown $U:$U {D}/files/history.json {D}/shared_prefs/cookies_settings.xml; chmod 600 {D}/files/history.json')
for theme in ('LIGHT','DARK','NIGHT'):
    put(theme); start(); time.sleep(3); n=theme.lower()
    for _ in range(3):
        if tap('Menu',True): time.sleep(2)
        if tap('History',True): break
    time.sleep(4); say(texts()[:20]); shot(n+'-history'); tap('Clear browsing data',True); time.sleep(3); say(texts()); shot(n+'-choices'); tap('Everything',True); time.sleep(2); shot(n+'-everything')
    tap('Clear',True); time.sleep(1.5); say(texts()); shot(n+'-cleared'); time.sleep(6); tap('Clear browsing data',True); time.sleep(3); shot(n+'-no-history'); tap('Cancel',True); time.sleep(1); sh(f'am force-stop {P}'); time.sleep(1)
# Large text: everything is still in reach.
sh('settings put system font_scale 1.6'); put('LIGHT'); start(); time.sleep(3)
for _ in range(3):
    if tap('Menu',True): time.sleep(2)
    if tap('History',True): break
time.sleep(3); tap('Clear browsing data',True); time.sleep(3); say(texts()); shot('large-text'); tap('Everything',True); time.sleep(1.5); shot('large-text-everything')
say(adb('logcat','-b','crash','-d')[-3000:] or 'no crash'); done()
