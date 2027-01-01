# The app as it is, on a phone with or without Google Play, which doesn't know this copy. Nothing should show.
from common import *
fresh(); p0=pid(); time.sleep(6); shot('start'); T=texts(); say(T[:20])
for i in range(2): sh('input keyevent 3'); time.sleep(3); sh(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(7)
page('https://example.com/',8); shot('page'); say(texts()[:12]); say('update question:',bool(find('pdate ready')),'message:',bool(find('work out')),'same app:',p0==pid())
say('\n'.join(l for l in adb('logcat','-d').splitlines() if 'PlayCore' in l or 'AppUpdate' in l)[:5000] or 'no word from Google\'s library')
say(adb('logcat','-b','crash','-d')[-3000:] or 'no crash'); done()
