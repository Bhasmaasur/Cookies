# Downloads from a private tab, beside those from a normal one.
from safe import *
import media
media.make(); fresh(); sh('rm -rf /sdcard/Download/Cookies')
page(H+'/one',8); menu('New private tab'); time.sleep(4); say(texts()[:12])
say('opened:',type_address(H+'/two','Second visitor'))
say(texts()[:12]); m=mark(); mid(); time.sleep(4); say('the question:',texts()[:16]); shot('question'); tap('Download',True); time.sleep(5)
say('the file is asked for as:',who(m,'/paper')); say('notifications:',shade()); say('Downloads, in front of the private tab:',downloads_page()[:14]); say('on the list that is kept:',kept())
say('== the normal tab'); tap('2',True) or tap('Tabs'); time.sleep(4); say(texts()[:24]); shot('tabs')
if not tap('First visitor',wait=6): tap('Tabs',True,wait=4) or tap('Normal',wait=4); time.sleep(2); say(texts()[:24]); tap('First visitor')
time.sleep(4); say(texts()[:12]); shot('normal-tab'); say('Downloads, in front of the normal tab:',downloads_page()[:14]); shot('normal-downloads')
m=mark(); mid(); time.sleep(4); say('the question:',texts()[:16]); tap('Download',True); time.sleep(5); say('the same file is asked for as:',who(m,'/paper')); say('notifications:',shade()); say('on the list that is kept:',kept())
say('finished:',wait_for(2,'diary')); time.sleep(3); say(sh('cd /sdcard/Download/Cookies; for f in diary*; do echo "$f: $(head -1 "$f")"; done; ls -la')); say('notifications:',shade())
say('== a video, from the private tab'); tap('2',True) or tap('Tabs'); time.sleep(4)
if not tap('Second visitor',wait=6): tap('Private',wait=4); time.sleep(2); say(texts()[:24]); tap('Second visitor')
time.sleep(4); say(texts()[:12]); m=mark(); say('started:',link(H+'/clip.html')); time.sleep(15)
say('it is asked for as:',who(m,'/slow/','/clip')); say('the private sign-in is in:',split(holds('guest42'))); say('the normal one:',split(holds('you4711'))); say('on the list that is kept:',kept()); say(files())
say('== the phone closes Cookies'); sh(f'am force-stop {P}'); time.sleep(2); start(); time.sleep(8); say('the private sign-in is in:',split(holds('guest42'))); say(files() or 'no files left'); say('Downloads:',downloads_page()[:14]); shot('after')
say('saved files stay:',sh('ls /sdcard/Download/Cookies')); say(adb('logcat','-b','crash','-d')[-3000:]); done()
