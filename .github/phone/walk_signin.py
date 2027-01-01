# Where a sign-in is kept while a video is downloaded, and what's left of it.
from safe import *
import media
media.make(); fresh(); sh('rm -rf /sdcard/Download/Cookies')
page(H+'/one',8); say(texts()[:12]); m=mark(); say('started:',link(H+'/clip.html'))
for i in range(4): time.sleep(6); say('   the sign-in is in:',split(holds('you4711')))
say(files()); say('asked with:',who(m,'/slow/','/clip')); shot('during')
say('== the phone closes Cookies in the middle of it'); sh(f'am force-stop {P}'); time.sleep(2); say('left behind:',split(holds('you4711')))
say('   and what an older version could have left'); sh(f'mkdir -p {X}/site/77; echo you4711 > {X}/site/77/known.json; echo you4711 > {D}/cache/site-cookies-9.txt; echo half > {X}/site/77/video.part; chown -R $(stat -c %u {D}) {D}/cache/site-cookies-9.txt {X}/site/77')
say(split(holds('you4711'))); start(); time.sleep(8); say('once Cookies has started again:',split(holds('you4711'))); say('the half of a video is still there:',sh(f'ls {X}/site/77'))
if not wait_for(1,'My clip',60):
    menu('Downloads'); time.sleep(2); say(texts()[:16]); shot('downloads'); tap('Resume') or tap('Try again') or tap('Retry')
say('finished:',wait_for(1,'My clip',200)); time.sleep(5); say('the sign-in after it:',split(holds('you4711'))); say(sh('ls -la /sdcard/Download/Cookies')); say(files())
say('== one that goes through without a stop'); page(H+'/one',8); link(H+'/clip.html'); say('finished:',wait_for(2,'My clip',200)); time.sleep(5); say('the sign-in after it:',split(holds('you4711'))); say(files())
say(adb('logcat','-b','crash','-d')[-3000:]); done()
