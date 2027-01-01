# Someone who has 2.5.1 gets the update: nothing they see changes. Then someone who had chosen for themselves.
from common import *
def look(name,mode):
    sh(f'cmd uimode night {mode}'); time.sleep(3); start(); calm(); say(name,'| phone',('dark' if mode=='yes' else 'light'),'| brightness',brightness()); shot(f'{name}-{mode}')
def row(name):
    if tap('Search or enter address',True): time.sleep(2); sh("input text 'cats'"); time.sleep(3); say(name,'| icons above the keyboard:',[t for t in texts() if 'Search once' in t or 'search icons' in t]); shot(name+'-row'); sh('input keyevent 4'); time.sleep(1); sh('input keyevent 4'); time.sleep(1)
def page_says(name):
    page('https://example.com/',10); say(name,'| sites can ask for a passkey:',evaluate('typeof PublicKeyCredential')); shot(name+'-page')
say('== opened once with 2.5.1, nothing chosen'); install('old'); fresh(False); time.sleep(5)
look('before','no'); look('before','yes'); row('before'); page_says('before'); say('before',kept()); sh(f'am force-stop {P}'); time.sleep(2); say('before',kept())
install('new',True); say('after install, not opened yet',kept()); look('after','no'); look('after','yes'); row('after'); page_says('after'); time.sleep(3); say('after',kept())
sh(f'am force-stop {P}'); look('after-again','no'); say('after again',kept())
say('== chosen in 2.5.1: Light, no icons, two lists, passkeys'); install('old'); fresh(False); sh(f'am force-stop {P}'); time.sleep(2)
f=f'/data/data/{P}/shared_prefs/cookies_settings.xml'; x=adb('exec-out','cat',f)
x=x.replace('</map>','<string name="theme_mode">LIGHT</string><string name="search_row"></string><string name="filter_topics">ai|1,de|1</string><boolean name="passkeys" value="true" /><boolean name="offer_account_emails" value="false" /></map>')
open('p.xml','w').write(x); adb('push','p.xml','/data/local/tmp/p.xml'); sh(f'cat /data/local/tmp/p.xml > {f}'); say('before',kept())
look('chosen-before','yes'); install('new',True); look('chosen-after','yes'); row('chosen-after'); say('after',kept())
say(adb('logcat','-b','crash','-d')[-3000:]); done()
