# The phone closes Cookies in the middle of a video: what's left of the sign-in, and that the video still comes in afterwards.
from safe import *
import media
media.make(); fresh(); sh('rm -rf /sdcard/Download/Cookies')
for n in (1,2):
    page(H+'/one',8); say('started:',link(H+'/clip.html')); time.sleep(3); L=split(holds('you4711')); sh(f'am force-stop {P}'); say('the sign-in was in:',L); time.sleep(2)
    say('left behind when Cookies was closed:',split(holds('you4711')))
    start(); time.sleep(3); say('once Cookies has started again:',split(holds('you4711'))); calm()
    if not wait_for(n,'My clip',30):
        menu('Downloads'); time.sleep(2); say(texts()[:16]); tap('Resume',wait=4) or tap('Try again',wait=4) or tap('Retry',wait=4)
    say('finished:',wait_for(n,'My clip',150)); time.sleep(5); say('the sign-in after it:',split(holds('you4711')))
    sh('input keyevent 4')
say(files()); say(adb('logcat','-b','crash','-d')[-3000:]); done()
