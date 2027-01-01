# How heavy each filter list is: what goes over the network, and what it is on the phone.
import re,subprocess,sys,os
s=open('app/src/main/java/app/cookies/browser/shields/Topics.kt').read(); m=open('app/src/main/java/app/cookies/browser/shields/ShieldsManager.kt').read()
K=dict(re.findall(r'const val ([A-Z]+) = "(https[^"]+)"',s+m)); o=open('out/lists.txt','w')
def full(x): return ''.join(K[a] if a else b for a,b in re.findall(r'([A-Z]+)|"([^"]*)"',x))
L=[('kind '+i,full(u)) for i,u in re.findall(r'kind\("([a-z-]+)", ".*", ((?:[A-Z]+ \+ )?"[^"]+")(?:, on = true)?\),',s)]
L+=[('region '+i,full(u)) for i,u in re.findall(r'region\("([a-z]+)", "[^"]*", "[^"]*", "[^"]*", (.*?)\),',s)]
L+=[('base '+n,full(u)) for n,u in re.findall(r'"([a-z-]+\.txt)" to ((?:[A-Z]+ \+ )?"[^"]+")',m)]
import gzip
from concurrent.futures import ThreadPoolExecutor
def weigh(a):
    k,(n,u)=a; f=f'/tmp/l{k}'
    r=subprocess.run(['curl','-sS','-L','-m','40','-H','Accept-Encoding: gzip','-A','okhttp/4.12.0','-o',f,'-w','%{http_code} %{size_download} %{time_total}',u],capture_output=True,text=True)
    b=open(f,'rb').read() if os.path.exists(f) else b''
    try: b=gzip.decompress(b) if b[:2]==b'\x1f\x8b' else b
    except Exception as e: return f'{n} {r.stdout} broken {e!r}'
    t=b.decode('utf8','replace').splitlines(); rules=[l for l in t if l and l[0]!='!' and l[0]!='[']
    return ' '.join(map(str,(n,r.stdout,r.stderr.strip()[:80],'raw',len(b),'rules',len(rules),'hiding-everywhere',sum(l.startswith('##') for l in rules),u)))
with ThreadPoolExecutor(8) as w: o.write('\n'.join(w.map(weigh,enumerate(L)))+'\n')
