# What the address bar says, beside what page is open.
from common import *
H='http://10.0.2.2:8000/'
def bar():
    N=nodes(); mid=sh('wm size').strip().split()[-1]
    return [(t or '['+d+']') for t,d,b in N if b[1]>1380 or b[3]<190]
def where(): return evaluate('location.href+" | "+document.title')
def note(name): say('  ',name,'| bar:',bar(),'| page:',where()); shot(name)
def link(to):
    say(evaluate('''(()=>{document.body.insertAdjacentHTML('afterbegin','<p id=k style="margin:120px 20px;font-size:24px"><a href="%s">A link to another page</a></p>');scrollTo(0,0);return 1})()'''%to)); time.sleep(1)
    r=evaluate("(()=>{const r=document.querySelector('#k a').getBoundingClientRect();return JSON.stringify({x:r.left+30,y:r.top+r.height/2,w:innerWidth})})()")
    v=json.loads(r[0][1]); d=720/v['w']; sh(f"input tap {int(v['x']*d)} {int(v['y']*d)+top()}")
fresh(); shot('start'); say(texts()[:25]); time.sleep(20)
for name,to,waits in (
    ('nothing','https://www.gstatic.com/generate_204',(2,6)),
    ('nothing-marked','https://www.gstatic.com/generate_204?fbclid=1',(2,6,20)),
    ('slow-marked','https://httpbin.org/delay/9?fbclid=1',(2,4,8)),
    ('file-marked','https://github.com/octocat/Hello-World/archive/refs/heads/master.zip?fbclid=1',(3,6)),
    ('page-marked','https://www.iana.org/help/example-domains?fbclid=1',(1,7)),
    ('page','https://www.iana.org/help/example-domains',(1,7)),
):
    page('https://example.com/',8); say('==',name); note(name+'-before'); link(to)
    last=0
    for w in waits: time.sleep(max(0,w-last)); last=w; note(f'{name}-after-{w}')
    if find('Cancel',True): tap('Cancel',True)
    sh('input keyevent 4') if name.startswith('file') else None
# An answer with an error and nothing in it, and a site that isn't there.
for name,u in (('gone',H+'gone'),('no-site','https://nothing-here.invalid/')):
    page(u,8); note(name)
# Typed in the bar.
page('https://example.com/',8)
for name,u,waits in (('typed-nothing','https://www.gstatic.com/generate_204',(1,6)),('typed-slow','https://httpbin.org/delay/9',(1,5,9)),('typed-page','https://www.iana.org/help/example-domains',(1,8))):
    say('==',name)
    if not tap('example.com',True,6): tap('iana.org',True,3)
    time.sleep(2); sh(f"input text '{u}'"); time.sleep(1); sh('input keyevent 66'); last=0
    for w in waits: time.sleep(max(0,w-last)); last=w; note(f'{name}-{w}')
    page('https://example.com/',8)
say('\n'.join(trace(120))); say(adb('logcat','-b','crash','-d')[-3000:]); done()
