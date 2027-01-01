# The lock that's offered when Cookies first opens.
from safe import *
def first():
    sh(f'am force-stop {P}'); sh(f'pm clear {P}'); sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS'); start(); calm(); time.sleep(4)
say('== a phone without a screen lock'); first(); say('offered:',bool(find('Lock Cookies?'))); shot('no-screen-lock')
say(sh('locksettings set-pin 1234')); sh(f'am force-stop {P}'); start(); calm(); time.sleep(4)
say('== it gets one. offered:',bool(find('Lock Cookies?'))); shot('offered'); tap('Not now',True); time.sleep(2)
for i in (1,2): sh(f'am force-stop {P}'); start(); time.sleep(4); say('offered again after Not now:',bool(find('Lock Cookies?')),'open:',bool(find('Menu',True)))
say('== a new install on a phone with a screen lock'); first(); say('offered:',bool(find('Lock Cookies?'))); tap('Lock it',True); time.sleep(5); say('it asks:',texts()[:12]); shot('asks')
sh('input text 1234'); time.sleep(1); sh('input keyevent 66'); time.sleep(5); say('after the PIN:',texts()[:12]); shot('on')
sh(f'am force-stop {P}'); start(); time.sleep(4); say('started again:',texts()[:12]); say('the page is in reach while locked:',bool(find('Search or enter address'))); shot('locked')
sh('input text 9999'); time.sleep(1); sh('input keyevent 66'); time.sleep(4); say('after a wrong PIN, in reach:',bool(find('Search or enter address'))); shot('wrong')
sh('input text 1234'); time.sleep(1); sh('input keyevent 66'); time.sleep(6); say('after the right one, in reach:',bool(find('Search or enter address'))); say('offered again:',bool(find('Lock Cookies?'))); shot('open')
say(sh('locksettings clear --old 1234')); say(adb('logcat','-b','crash','-d')[-3000:]); done()
